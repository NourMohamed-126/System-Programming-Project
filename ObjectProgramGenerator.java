import java.util.ArrayList;
import java.util.List;

/**
 * Builds the H, T and E records.
 *
 * T record format:  T + start(6 hex) + length(2 hex) + mask(3 hex) + code
 *
 * A T record is closed (and a new one started):
 *   - when it reaches 30 bytes, or the next item is not contiguous;
 *   - right after an item whose relocation bit is 1 (mask != 0);
 *   - on a FLUSH (a forward-referenced symbol was defined / a literal pool
 *     was placed) and before every correction record.
 */
public class ObjectProgramGenerator {

    private static final int MAX_BYTES = 30;

    private final PassOneResult passOneResult;
    private final ObjectCodeGenerator objectCodeGenerator;

    private final List<String> records;
    private final List<String> errors;

    // the currently open T record
    private final StringBuilder data = new StringBuilder();
    private int recordStart = -1;
    private int nextAddress = -1;
    private int currentMask = 0;

    public ObjectProgramGenerator(PassOneResult passOneResult) {

        this.passOneResult = passOneResult;
        this.objectCodeGenerator = new ObjectCodeGenerator(passOneResult);

        this.records = new ArrayList<>();
        this.errors = new ArrayList<>();
    }

    public List<String> generate() {

        records.clear();
        errors.clear();
        data.setLength(0);
        currentMask = 0;

        List<ObjItem> items = objectCodeGenerator.generate();

        errors.addAll(objectCodeGenerator.getErrors());

        records.add(generateHeader());

        packTextRecords(items);

        records.add(generateEnd());

        return records;
    }

    // ------------------------------------------------------------------
    // H
    // ------------------------------------------------------------------

    private String generateHeader() {

        String name = passOneResult.getProgramName();

        if (name == null) {
            name = "";
        }

        if (name.length() > 6) {
            name = name.substring(0, 6);
        }

        return String.format(
                "H%-6s%06X%06X",
                name,
                passOneResult.getStartAddress(),
                passOneResult.getProgramLength()
        );
    }

    // ------------------------------------------------------------------
    // T
    // ------------------------------------------------------------------

    private void packTextRecords(List<ObjItem> items) {

        for (ObjItem item : items) {

            switch (item.getKind()) {

                case FLUSH:
                    closeRecord();
                    break;

                case CORRECTION:
                    closeRecord();
                    if (isValidCode(item)) {
                        appendCode(item.getAddress(), item.getCode());
                        currentMask = item.getMask();
                        closeRecord();
                    }
                    break;

                default:
                    addData(item);
                    break;
            }
        }

        closeRecord();
    }

    private void addData(ObjItem item) {

        if (!isValidCode(item)) {
            return;
        }

        String code = item.getCode().toUpperCase();
        int address = item.getAddress();
        int bytes = code.length() / 2;

        // gap in the addresses (RESW/RESB, an error statement, ...)
        if (data.length() > 0 && address != nextAddress) {
            closeRecord();
        }

        if (bytes <= MAX_BYTES) {

            // an instruction is never split between two records
            if (data.length() / 2 + bytes > MAX_BYTES) {
                closeRecord();
            }

            appendCode(address, code);

            if (item.getMask() != 0) {
                // relocation bit = 1: cut right after this item
                currentMask = item.getMask();
                closeRecord();
            } else if (data.length() / 2 == MAX_BYTES) {
                closeRecord();
            }

            return;
        }

        // long BYTE / literal data (never relocated): split at 30 bytes
        int position = 0;

        while (position < code.length()) {

            int room = MAX_BYTES - data.length() / 2;

            if (room == 0) {
                closeRecord();
                continue;
            }

            int chunk = Math.min(room, (code.length() - position) / 2);

            appendCode(address, code.substring(position, position + chunk * 2));

            position += chunk * 2;
            address += chunk;

            if (data.length() / 2 == MAX_BYTES) {
                closeRecord();
            }
        }
    }

    private boolean isValidCode(ObjItem item) {

        String code = item.getCode();

        if (code == null
                || code.isEmpty()
                || !code.toUpperCase().matches("[0-9A-F]+")
                || code.length() % 2 != 0) {

            errors.add("Invalid object code at address "
                    + String.format("%06X", item.getAddress()));
            return false;
        }

        return true;
    }

    private void appendCode(int address, String code) {

        if (data.length() == 0) {
            recordStart = address;
        }

        data.append(code.toUpperCase());
        nextAddress = address + code.length() / 2;
    }

    private void closeRecord() {

        if (data.length() == 0) {
            currentMask = 0;
            return;
        }

        records.add(String.format(
                "T%06X%02X%03X%s",
                recordStart,
                data.length() / 2,
                currentMask,
                data));

        data.setLength(0);
        recordStart = -1;
        nextAddress = -1;
        currentMask = 0;
    }

    // ------------------------------------------------------------------
    // E
    // ------------------------------------------------------------------

    private String generateEnd() {

        // No END operand -> address of the first executable instruction.
        int executionAddress = objectCodeGenerator.getFirstExecutableAddress();

        if (executionAddress < 0) {
            executionAddress = passOneResult.getStartAddress();
        }

        String operand = passOneResult.getEndOperand();

        if (operand != null && !operand.trim().isEmpty()) {

            operand = operand.trim();

            SymbolEntry symbol =
                    passOneResult.getSymbolTable()
                            .getSymbol(operand.toUpperCase());

            if (symbol != null && symbol.isDefined()) {

                executionAddress = symbol.getAddress();

            } else {

                errors.add("Undefined END operand: " + operand);
            }
        }

        return String.format("E%06X", executionAddress);
    }

    public List<String> getRecords() {
        return records;
    }

    public List<String> getErrors() {
        return errors;
    }
}