
import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class PassOne {

    private final AssemblyReader assemblyReader;
    private final Rearrangement rearrangement;

    private int locctr;
    private int startAddress;

    private PassOneResult result;

    public PassOne(
            AssemblyReader assemblyReader,
            Rearrangement rearrangement) {

        this.assemblyReader = assemblyReader;
        this.rearrangement = rearrangement;
    }

    public PassOneResult run(String filePath) throws IOException {

        locctr = 0;
        startAddress = 0;

        List<SourceLine> originalLines =
                assemblyReader.read(filePath);

        rearrangement.run(originalLines);

        List<SourceLine> lines =
                rearrangement.rearrangedLines;

        result = new PassOneResult();

        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Empty source file");
        }

        processStart(lines.get(0));

        boolean endFound = false;

        for (int i = 1; i < lines.size(); i++) {

            SourceLine line = lines.get(i);

            if (line.skip) {
                addIntermediate(line, locctr, 0, null);
                continue;
            }

            String opcode = getOpcode(line);

            if (opcode.equals("END")) {

                processLiteralPool();

                result.setEndOperand(line.operand);

                addIntermediate(line, locctr, 0, null);

                endFound = true;
                break;
            }

            int currentAddress = locctr;

            int size;

            try {
                size = rearrangement.getSize(line);
            } catch (IllegalArgumentException e) {

                addIntermediate(
                        line,
                        currentAddress,
                        0,
                        e.getMessage()
                );

                result.addError(
                        "Line " + line.lineNum + ": " + e.getMessage()
                );

                continue;
            }

            String lineError = null;

            if (line.hasLabel()) {
                lineError = defineLabel(line);
            }

            switch (opcode) {

                case "LTORG":

                    addIntermediate(
                            line,
                            currentAddress,
                            0,
                            lineError
                    );

                    processLiteralPool();
                    break;

                case "RESW":
                case "RESB":
                case "WORD":
                case "BYTE":

                    processDataStatement(
                            line,
                            currentAddress,
                            size,
                            lineError
                    );

                    break;

                case "START":

                    addIntermediate(
                            line,
                            currentAddress,
                            0,
                            "START is only allowed at the beginning"
                    );

                    result.addError(
                            "Line " + line.lineNum
                                    + ": START is only allowed at the beginning"
                    );

                    break;

                default:

                    processInstruction(
                            line,
                            currentAddress,
                            size,
                            lineError
                    );

                    break;
            }
        }

        if (!endFound) {

            result.addError("Missing END statement");

        }

        result.setProgramLength(locctr - startAddress);

        return result;
    }

    private void processStart(SourceLine line) {

        if (!getOpcode(line).equals("START")) {
            throw new IllegalArgumentException(
                    "Program must begin with START"
            );
        }

        if (line.operand == null
                || !line.operand.trim().matches("[0-9A-Fa-f]+")) {

            throw new IllegalArgumentException(
                    "Invalid START address"
            );
        }

        try {

            startAddress =
                    Integer.parseInt(line.operand.trim(), 16);

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "START address is out of range"
            );
        }

        if (startAddress < 0 || startAddress > 0xFFFFF) {
            throw new IllegalArgumentException(
                    "START address is out of SIC/XE range"
            );
        }

        locctr = startAddress;

        result.setStartAddress(startAddress);

        result.setProgramName(
                line.label == null ? "" : line.label
        );

        addIntermediate(line, locctr, 0, null);
    }

    private String defineLabel(SourceLine line) {

        String label = normalizeSymbol(line.label);

        SymbolEntry existing =
                result.getSymbolTable().getSymbol(label);

        if (existing != null && existing.isDefined()) {

            String error = "Duplicate symbol: " + label;

            result.addError(
                    "Line " + line.lineNum + ": " + error
            );

            return error;
        }

        List<ForwardReference> references =
                result.getSymbolTable().defineSymbol(
                        label,
                        locctr
                );

        result.addResolvedSymbolReferences(
                label,
                references
        );

        return null;
    }

    private void processDataStatement(
            SourceLine line,
            int address,
            int size,
            String error) {

        String opcode = getOpcode(line);

        if (opcode.equals("WORD")) {
            registerWordReference(line, address);
        }

        addIntermediate(
                line,
                address,
                size,
                error
        );

        locctr += size;
    }

    private void processInstruction(
            SourceLine line,
            int address,
            int size,
            String error) {

        String opcode = getOpcode(line);

        if (!isKnownInstruction(opcode)) {

            String message =
                    "Unknown instruction: " + opcode;

            addIntermediate(
                    line,
                    address,
                    size,
                    message
            );

            result.addError(
                    "Line " + line.lineNum + ": " + message
            );

            locctr += size;

            return;
        }

        registerSymbolReference(line, address);

        registerLiteralReference(line, address);

        addIntermediate(
                line,
                address,
                size,
                error
        );

        locctr += size;
    }

    private void registerSymbolReference(
            SourceLine line,
            int address) {

        String opcode = getOpcode(line);

        if (line.operand == null
                || line.operand.trim().isEmpty()) {
            return;
        }

        // Format 1, 2 and 5 do not use ordinary symbol references.
        if (isFormat1(opcode)
                || isFormat2(opcode)
                || isFormat5(opcode)) {
            return;
        }

        String operand = line.operand.trim();

        // Remove immediate or indirect prefix.
        if (operand.startsWith("#")
                || operand.startsWith("@")) {

            operand = operand.substring(1).trim();
        }

        // Remove indexed register.
        int comma = operand.indexOf(',');

        if (comma != -1) {
            operand = operand.substring(0, comma).trim();
        }

        // Literal reference is handled separately.
        if (operand.startsWith("=")) {
            return;
        }

        // Numeric constants are not symbols.
        if (isNumeric(operand)) {
            return;
        }

        if (!isValidSymbol(operand)) {
            return;
        }

        operand = normalizeSymbol(operand);

        SymbolEntry symbol =
                result.getSymbolTable().getSymbol(operand);

        if (symbol == null || !symbol.isDefined()) {

            result.getSymbolTable().addForwardReference(
                    operand,
                    address,
                    line.lineNum,
                    line
            );
        }
    }

    private void registerWordReference(
            SourceLine line,
            int address) {

        if (line.operand == null) {
            return;
        }

        String operand = line.operand.trim();

        if (!isValidSymbol(operand)) {
            return;
        }

        operand = normalizeSymbol(operand);

        SymbolEntry symbol =
                result.getSymbolTable().getSymbol(operand);

        if (symbol == null || !symbol.isDefined()) {

            result.getSymbolTable().addForwardReference(
                    operand,
                    address,
                    line.lineNum,
                    line
            );
        }
    }

    private void registerLiteralReference(
            SourceLine line,
            int address) {

        if (line.operand == null) {
            return;
        }

        String operand = line.operand.trim();

        if (operand.startsWith("=")) {

            result.getLiteralTable().addReference(
                    operand,
                    address,
                    line
            );
        }
    }

    private void processLiteralPool() {

        List<LiteralEntry> pending =
                result.getLiteralTable().getUnplacedLiterals();

        for (LiteralEntry literal : pending) {

            List<LiteralReference> references =
                    result.getLiteralTable().placeLiteral(
                            literal.getText(),
                            locctr
                    );

            result.addResolvedLiteralReferences(
                    literal.getText(),
                    references
            );

            locctr += literal.getLength();
        }
    }

    private boolean isValidSymbol(String operand) {

        return operand != null
                && operand.matches("[A-Za-z][A-Za-z0-9_]*");
    }

    private boolean isNumeric(String operand) {

        if (operand == null) {
            return false;
        }

        return operand.matches("[+-]?\\d+")
                || operand.matches("0[xX][0-9A-Fa-f]+");
    }

    private boolean isKnownInstruction(String opcode) {

        return assemblyReader.MNEMONICS.contains(opcode);
    }

    private boolean isFormat1(String opcode) {

        return opcode.equals("FIX")
                || opcode.equals("FLOAT")
                || opcode.equals("NORM");
    }

    private boolean isFormat2(String opcode) {

        return opcode.equals("ADDR")
                || opcode.equals("CLEAR")
                || opcode.equals("COMPR")
                || opcode.equals("DIVR")
                || opcode.equals("MULR")
                || opcode.equals("RMO")
                || opcode.equals("SHIFTL")
                || opcode.equals("SHIFTR")
                || opcode.equals("SUBR")
                || opcode.equals("SVC")
                || opcode.equals("TIXR");
    }

    private boolean isFormat5(String opcode) {

        return opcode.equals("ADDK")
                || opcode.equals("SUBK");
    }

    private boolean isValidSymbolReference(String opcode) {

        return !isFormat1(opcode)
                && !isFormat2(opcode)
                && !isFormat5(opcode);
    }

    private String normalizeSymbol(String symbol) {

        return symbol.trim().toUpperCase(Locale.ROOT);
    }

    private String getOpcode(SourceLine line) {

        if (line.opcode == null) {
            return "";
        }

        String opcode =
                line.opcode.trim().toUpperCase(Locale.ROOT);

        if (opcode.startsWith("+")
                || opcode.startsWith("&")) {

            opcode = opcode.substring(1);
        }

        return opcode;
    }

    private void addIntermediate(
            SourceLine line,
            int address,
            int size,
            String error) {

        result.addIntermediateLine(
                new IntermediateLine(
                        line,
                        address,
                        size,
                        error
                )
        );
    }
}
