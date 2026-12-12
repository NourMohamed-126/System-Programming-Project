import java.io.IOException;
import java.util.List;

    public class PassOne {

        private final AssemblyReader assemblyReader;
        private final Rearrangement rearrangement;

        private int locctr;
        private int startAddress;

        private PassOneResult result;

        public PassOne(AssemblyReader assemblyReader,
                       Rearrangement rearrangement) {

            this.assemblyReader = assemblyReader;
            this.rearrangement = rearrangement;
        }

        public PassOneResult run(String filePath) throws IOException {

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
                    break;
                }

                int currentAddress = locctr;
                int size = rearrangement.getSize(line);

                if (line.hasLabel()) {
                    defineLabel(line);
                }

                switch (opcode) {

                    case "LTORG":
                        addIntermediate(line, currentAddress, 0, null);
                        processLiteralPool();
                        break;

                    case "RESW":
                    case "RESB":
                    case "WORD":
                    case "BYTE":
                        processDataStatement(line, currentAddress, size);
                        break;

                    case "START":
                        addError(line, "START is only allowed at the beginning");
                        addIntermediate(line, currentAddress, 0,
                                "Invalid START position");
                        break;

                    default:
                        processInstruction(line, currentAddress, size);
                        break;
                }
            }


            result.setProgramLength(locctr - startAddress);

            return result;
        }

        private void processStart(SourceLine line) {

            if (!getOpcode(line).equals("START")) {
                throw new IllegalArgumentException("Program must begin with START");
            }

            try {
                startAddress = Integer.parseInt(line.operand.trim(), 16);
            } catch (Exception e) {
                throw new IllegalArgumentException("Invalid START address");
            }

            locctr = startAddress;

            result.setStartAddress(startAddress);
            result.setProgramName(line.label == null ? "" : line.label);

            addIntermediate(line, locctr, 0, null);
        }

        private void defineLabel(SourceLine line) {

            SymbolEntry existing = result.getSymbolTable().getSymbol(line.label);

            if (existing != null && existing.isDefined()) {
                addError(line, "Duplicate symbol: " + line.label);
                return;
            }

            result.getSymbolTable().defineSymbol(line.label, locctr);
        }

        private void processDataStatement(SourceLine line, int address, int size) {

            String opcode = getOpcode(line);

            if (opcode.equals("WORD")) {
                registerWordReference(line, address);
            }

            if (opcode.equals("RESW") || opcode.equals("RESB")) {
                addIntermediate(line, address, size, null);
                locctr += size;
                return;
            }

            addIntermediate(line, address, size, null);
            locctr += size;
        }

        private void processInstruction(SourceLine line, int address, int size) {

            String opcode = getOpcode(line);

            if (!isKnownInstruction(opcode)) {
                addIntermediate(
                        line, address, size,
                        "Unknown instruction: " + opcode
                );

                addError(line, "Unknown instruction: " + opcode);

                locctr += size;
                return;
            }

            registerSymbolReference(line, address);
            registerLiteralReference(line, address);

            addIntermediate(line, address, size, null);

            locctr += size;
        }

        private void registerSymbolReference(
                SourceLine line, int address) {

            String operand = line.operand;

            if (operand == null || operand.isBlank()) {
                return;
            }

            operand = operand.trim();

            if (operand.startsWith("#") || operand.startsWith("@")) {
                operand = operand.substring(1).trim();
            }

            int comma = operand.indexOf(',');

            if (comma != -1) {
                operand = operand.substring(0, comma).trim();
            }

            if (operand.startsWith("=")) {
                return;
            }

            if (operand.matches("[+-]?\\d+")) {
                return;
            }

            if (!isValidSymbol(operand)) {
                return;
            }

            SymbolEntry symbol =
                    result.getSymbolTable().getSymbol(operand);

            if (symbol == null || !symbol.isDefined()) {

                result.getSymbolTable().addForwardReference(operand, address, line.lineNum, line);
            }
        }

        private void registerWordReference(
                SourceLine line, int address) {

            if (line.operand == null) {
                return;
            }

            String operand = line.operand.trim();

            if (!isValidSymbol(operand)) {
                return;
            }

            SymbolEntry symbol =
                    result.getSymbolTable().getSymbol(operand);

            if (symbol == null || !symbol.isDefined()) {

                result.getSymbolTable().addForwardReference(operand, address, line.lineNum, line);
            }
        }

        private void registerLiteralReference(
                SourceLine line, int address) {

            if (line.operand == null) {
                return;
            }

            String operand = line.operand.trim();

            if (operand.startsWith("=")) {

                result.getLiteralTable().addReference(operand, address, line);
            }
        }

        private void processLiteralPool() {

            List<LiteralEntry> pending =
                    result.getLiteralTable().getUnplacedLiterals();

            for (LiteralEntry literal : pending) {

                result.getLiteralTable().placeLiteral(
                        literal.getText(), locctr
                );

                locctr += literal.getLength();
            }
        }

        private boolean isValidSymbol(String operand) {

            return operand.matches(
                    "[A-Za-z][A-Za-z0-9_]*"
            );
        }

        private boolean isKnownInstruction(String opcode) {

            return assemblyReader.MNEMONICS.contains(opcode)
                    || assemblyReader.MNEMONICS.contains("+" + opcode)
                    || assemblyReader.MNEMONICS.contains("&" + opcode);
        }

        private String getOpcode(SourceLine line) {

            if (line.opcode == null) {
                return "";
            }

            String opcode = line.opcode.trim().toUpperCase();

            if (opcode.startsWith("+") || opcode.startsWith("&")) {
                opcode = opcode.substring(1);
            }

            return opcode;
        }

        private void addIntermediate(SourceLine line, int address, int size, String error) {

            result.addIntermediateLine(new IntermediateLine(line, address, size, error)
            );
        }

        private void addError(SourceLine line, String message) {

            System.out.println("Line " + line.lineNum + ": " + message);
        }
    }

