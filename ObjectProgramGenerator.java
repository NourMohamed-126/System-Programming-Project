
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ObjectProgramGenerator {

    private final PassOneResult passOneResult;
    private final ObjectCodeGenerator objectCodeGenerator;

    private final List<String> records;
    private final List<String> errors;

    public ObjectProgramGenerator(PassOneResult passOneResult) {

        this.passOneResult = passOneResult;

        this.objectCodeGenerator =
                new ObjectCodeGenerator(passOneResult);

        this.records = new ArrayList<>();
        this.errors = new ArrayList<>();
    }

    public List<String> generate() {

        records.clear();
        errors.clear();

        Map<Integer, String> objectCodes =
                objectCodeGenerator.generate();

        errors.addAll(objectCodeGenerator.getErrors());

        records.add(generateHeader());

        generateTextRecords(objectCodes);

        records.addAll(
                objectCodeGenerator.getCorrectionTextRecords()
        );

        records.addAll(
                objectCodeGenerator.getModificationRecords()
        );

        records.add(generateEnd());

        return records;
    }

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

    private void generateTextRecords(
            Map<Integer, String> objectCodes) {

        StringBuilder data = new StringBuilder();

        int recordStart = -1;
        int nextAddress = -1;

        for (Map.Entry<Integer, String> entry :
                objectCodes.entrySet()) {

            int address = entry.getKey();
            String code = entry.getValue();

            if (code == null || code.isEmpty()) {
                continue;
            }

            code = code.toUpperCase();

            if (!code.matches("[0-9A-F]+")
                    || code.length() % 2 != 0) {

                errors.add(
                        "Invalid object code at address "
                                + String.format("%06X", address)
                );

                continue;
            }

            int position = 0;

            while (position < code.length()) {

                if (data.length() == 0) {
                    recordStart = address;
                    nextAddress = address;
                }

                if (address != nextAddress) {

                    addTextRecord(recordStart, data);

                    data.setLength(0);

                    recordStart = address;
                    nextAddress = address;
                }

                int remainingBytes =
                        (code.length() - position) / 2;

                int currentRecordBytes =
                        data.length() / 2;

                int availableBytes =
                        30 - currentRecordBytes;

                if (availableBytes == 0) {

                    addTextRecord(recordStart, data);

                    data.setLength(0);

                    recordStart = address;
                    nextAddress = address;

                    continue;
                }

                int bytesToAdd = Math.min(
                        remainingBytes,
                        availableBytes
                );

                int charactersToAdd = bytesToAdd * 2;

                data.append(
                        code,
                        position,
                        position + charactersToAdd
                );

                position += charactersToAdd;

                address += bytesToAdd;
                nextAddress = address;

                if (data.length() / 2 == 30) {

                    addTextRecord(recordStart, data);

                    data.setLength(0);
                    recordStart = -1;
                }
            }
        }

        if (data.length() > 0) {
            addTextRecord(recordStart, data);
        }
    }

    private void addTextRecord(
            int address,
            StringBuilder data) {

        if (data.length() == 0) {
            return;
        }

        int length = data.length() / 2;

        records.add(
                String.format(
                        "T%06X%02X%s",
                        address,
                        length,
                        data
                )
        );
    }

    private String generateEnd() {

        String operand = passOneResult.getEndOperand();

        int executionAddress =
                passOneResult.getStartAddress();

        if (operand != null && !operand.trim().isEmpty()) {

            operand = operand.trim();

            SymbolEntry symbol =
                    passOneResult.getSymbolTable()
                            .getSymbol(operand.toUpperCase());

            if (symbol != null && symbol.isDefined()) {

                executionAddress = symbol.getAddress();

            } else {

                errors.add(
                        "Undefined END operand: " + operand
                );
            }
        }

        return String.format(
                "E%06X",
                executionAddress
        );
    }

    public List<String> getRecords() {
        return records;
    }

    public List<String> getErrors() {
        return errors;
    }
}
