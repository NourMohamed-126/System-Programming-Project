
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class ObjectCodeGenerator {

    private final PassOneResult passOneResult;

    private final Map<Integer, String> objectCodes;
    private final List<String> modificationRecords;
    private final List<String> correctionTextRecords;
    private final List<String> errors;

    private static final Map<String, Integer> REGISTERS =
            new LinkedHashMap<>();

    static {
        REGISTERS.put("A", 0);
        REGISTERS.put("X", 1);
        REGISTERS.put("L", 2);
        REGISTERS.put("B", 3);
        REGISTERS.put("S", 4);
        REGISTERS.put("T", 5);
        REGISTERS.put("F", 6);
        REGISTERS.put("PC", 8);
        REGISTERS.put("SW", 9);
    }

    public ObjectCodeGenerator(PassOneResult passOneResult) {
        this.passOneResult = passOneResult;
        this.objectCodes = new TreeMap<>();
        this.modificationRecords = new ArrayList<>();
        this.correctionTextRecords = new ArrayList<>();
        this.errors = new ArrayList<>();
    }

    public Map<Integer, String> generate() {

        objectCodes.clear();
        modificationRecords.clear();
        correctionTextRecords.clear();
        errors.clear();

        for (IntermediateLine line :
                passOneResult.getIntermediateLines()) {

            SourceLine source = line.getSourceLine();

            if (source == null || source.skip) {
                continue;
            }

            if (!line.getErrors().isEmpty()) {
                errors.addAll(line.getErrors());
                continue;
            }

            try {
                String objectCode = generateLine(line);

                if (objectCode != null && !objectCode.isEmpty()) {
                    objectCodes.put(line.getAddress(), objectCode);
                }

            } catch (Exception e) {
                errors.add(
                        "Line " + source.lineNum + ": " + e.getMessage()
                );
            }
        }

        generateLiteralObjectCodes();
        generateForwardReferenceCorrections();

        return objectCodes;
    }

    private String generateLine(IntermediateLine line) {

        SourceLine source = line.getSourceLine();

        String originalOpcode =
                source.opcode.trim().toUpperCase();

        String opcode = originalOpcode;

        boolean extended = opcode.startsWith("+");
        boolean format6 = opcode.startsWith("&");

        if (extended || format6) {
            opcode = opcode.substring(1);
        }

        switch (opcode) {

            case "START":
            case "END":
            case "LTORG":
            case "RESW":
            case "RESB":
                return null;

            case "BYTE":
                return generateByte(source.operand);

            case "WORD":
                return generateWord(
                        source.operand,
                        line.getAddress()
                );

            default:
                break;
        }

        Integer format = OpcodeTable.getFormat(opcode);
        Integer opcodeValue = OpcodeTable.getOpcode(opcode);

        if (format == null || opcodeValue == null) {
            throw new IllegalArgumentException(
                    "Unsupported instruction: " + opcode
            );
        }

        if (format6) {

            if (format != 3) {
                throw new IllegalArgumentException(
                        "Format 6 requires a Format 3 base instruction"
                );
            }

            return generateFormat6(
                    opcodeValue,
                    source.operand,
                    line.getAddress()
            );
        }

        if (format == 5) {
            return generateFormat5(
                    opcodeValue,
                    source.operand
            );
        }

        if (extended) {

            if (format != 3) {
                throw new IllegalArgumentException(
                        "Extended format is only valid for Format 3 instructions"
                );
            }

            return generateFormat4(
                    opcodeValue,
                    source.operand,
                    line.getAddress()
            );
        }

        switch (format) {

            case 1:
                return generateFormat1(opcodeValue);

            case 2:
                return generateFormat2(
                        opcodeValue,
                        source.operand
                );

            case 3:
                return generateFormat3(
                        opcodeValue,
                        source.operand,
                        line.getAddress(),
                        line.getSize()
                );

            default:
                throw new IllegalArgumentException(
                        "Invalid instruction format: " + format
                );
        }
    }

    private String generateFormat1(int opcode) {
        return hex(opcode, 2);
    }

    private String generateFormat2(int opcode, String operand) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing Format 2 operand"
            );
        }

        String[] parts =
                operand.trim().toUpperCase().split(",");

        int r1;
        int r2 = 0;

        if (opcode == 0xB0) {

            if (parts.length != 1) {
                throw new IllegalArgumentException(
                        "SVC requires one service number"
                );
            }

            int service = parseNumber(parts[0]);

            if (service < 0 || service > 15) {
                throw new IllegalArgumentException(
                        "Invalid SVC number"
                );
            }

            return hex(opcode, 2)
                    + hex(service << 4, 2);
        }

        if (parts.length == 1) {

            r1 = getRegister(parts[0]);

        } else if (parts.length == 2) {

            r1 = getRegister(parts[0]);

            if (opcode == 0xA4 || opcode == 0xA8) {

                int shift = parseNumber(parts[1]);

                if (shift < 1 || shift > 16) {
                    throw new IllegalArgumentException(
                            "Shift amount must be between 1 and 16"
                    );
                }

                r2 = shift - 1;

            } else {

                r2 = getRegister(parts[1]);
            }

        } else {

            throw new IllegalArgumentException(
                    "Invalid Format 2 operands"
            );
        }

        return hex(opcode, 2)
                + hex((r1 << 4) | r2, 2);
    }

    private String generateFormat3(
            int opcode,
            String operand,
            int address,
            int size) {

        if (operand == null || operand.trim().isEmpty()) {

            if (opcode == 0x4C) {
                return hex(opcode | 3, 2) + "0000";
            }

            throw new IllegalArgumentException("Missing operand");
        }

        Addressing addressing = parseAddressing(operand);

        int ni = addressing.ni;
        int x = addressing.indexed ? 1 : 0;

        int b = 0;
        int p = 0;
        int e = 0;

        int displacement;

        if (isNumeric(addressing.operand)) {

            displacement = parseNumber(addressing.operand);

            if (displacement < 0 || displacement > 0xFFF) {
                throw new IllegalArgumentException(
                        "Format 3 constant is out of range"
                );
            }

        } else {

            int target = getTargetAddress(addressing.operand);

            int pc = address + size;

            displacement = target - pc;

            if (displacement >= -2048 && displacement <= 2047) {

                p = 1;

                if (displacement < 0) {
                    displacement &= 0xFFF;
                }

            } else {

                throw new IllegalArgumentException(
                        "Target is outside PC-relative range; use extended format"
                );
            }
        }

        int first = opcode | ni;

        int second =
                (x << 7)
                        | (b << 6)
                        | (p << 5)
                        | (e << 4)
                        | ((displacement >> 8) & 0x0F);

        int third = displacement & 0xFF;

        return hex(first, 2)
                + hex(second, 2)
                + hex(third, 2);
    }

    private String generateFormat4(
            int opcode,
            String operand,
            int address) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing Format 4 operand");
        }

        Addressing addressing = parseAddressing(operand);

        int target;

        boolean relocatable =
                !isNumeric(addressing.operand);

        if (relocatable) {
            target = getTargetAddress(addressing.operand);
        } else {
            target = parseNumber(addressing.operand);
        }

        if (target < 0 || target > 0xFFFFF) {
            throw new IllegalArgumentException(
                    "Format 4 address is out of range"
            );
        }

        int first = opcode | addressing.ni;

        int second =
                (addressing.indexed ? 0x80 : 0)
                        | 0x10
                        | ((target >> 16) & 0x0F);

        String objectCode =
                hex(first, 2)
                        + hex(second, 2)
                        + hex(target, 4);

        if (relocatable) {
            modificationRecords.add(
                    String.format("M%06X05", address + 1)
            );
        }

        return objectCode;
    }

    private String generateFormat5(int opcode, String operand) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing Format 5 operands"
            );
        }

        String[] parts =
                operand.trim().toUpperCase().split(",");

        if (parts.length != 2) {
            throw new IllegalArgumentException(
                    "Format 5 requires Register,Constant"
            );
        }

        int register = getRegister(parts[0].trim());
        int constant = parseNumber(parts[1].trim());

        if (constant < 0 || constant > 0xFFF) {
            throw new IllegalArgumentException(
                    "Format 5 constant must be between 0 and 4095"
            );
        }

        return hex(opcode, 2)
                + hex(register, 1)
                + hex(constant, 3);
    }

    private String generateFormat6(
            int opcode,
            String operand,
            int address) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing Format 6 operand"
            );
        }

        Addressing addressing = parseAddressing(operand);

        int target;

        if (isNumeric(addressing.operand)) {
            target = parseNumber(addressing.operand);
        } else {
            target = getTargetAddress(addressing.operand);
        }

        if (target < 0 || target > 0xFFF) {
            throw new IllegalArgumentException(
                    "Format 6 address must be between 0 and 4095"
            );
        }

        int first = opcode | addressing.ni;

        int second =
                (addressing.indexed ? 0x80 : 0)
                        | ((target >> 8) & 0x0F);

        int third = target & 0xFF;

        return hex(first, 2)
                + hex(second, 2)
                + hex(third, 2);
    }

    private String generateByte(String operand) {

        if (operand == null || operand.length() < 3) {
            throw new IllegalArgumentException("Invalid BYTE operand");
        }

        String value = operand.trim();

        if (value.charAt(1) != '\''
                || value.charAt(value.length() - 1) != '\'') {
            throw new IllegalArgumentException("Invalid BYTE syntax");
        }

        char type = Character.toUpperCase(value.charAt(0));

        String content =
                value.substring(2, value.length() - 1);

        if (type == 'C') {

            StringBuilder result = new StringBuilder();

            for (char c : content.toCharArray()) {
                result.append(hex((int) c, 2));
            }

            return result.toString();
        }

        if (type == 'X') {

            if (!content.matches("[0-9A-Fa-f]+")
                    || content.length() % 2 != 0) {
                throw new IllegalArgumentException(
                        "Invalid hexadecimal BYTE"
                );
            }

            return content.toUpperCase();
        }

        throw new IllegalArgumentException("Unknown BYTE type");
    }

    private String generateWord(String operand, int address) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing WORD operand");
        }

        String value = operand.trim();

        int number;

        if (isNumeric(value)) {

            number = parseNumber(value);

        } else {

            number = getTargetAddress(value);

            modificationRecords.add(
                    String.format("M%06X06", address)
            );
        }

        if (number < -0x800000 || number > 0xFFFFFF) {
            throw new IllegalArgumentException("WORD value is out of range");
        }

        return hex(number & 0xFFFFFF, 6);
    }

    private void generateLiteralObjectCodes() {

        for (LiteralEntry literal :
                passOneResult.getLiteralTable().getAllLiterals()) {

            if (!literal.isPlaced()) {
                errors.add(
                        "Literal was not placed: " + literal.getText()
                );
                continue;
            }

            String text = literal.getText();

            if (text.length() < 4) {
                errors.add("Invalid literal: " + text);
                continue;
            }

            String value =
                    text.substring(3, text.length() - 1);

            String objectCode;

            if (Character.toUpperCase(text.charAt(1)) == 'C') {

                StringBuilder result = new StringBuilder();

                for (char c : value.toCharArray()) {
                    result.append(hex((int) c, 2));
                }

                objectCode = result.toString();

            } else if (Character.toUpperCase(text.charAt(1)) == 'X') {

                objectCode = value.toUpperCase();

            } else {

                errors.add("Unknown literal type: " + text);
                continue;
            }

            objectCodes.put(literal.getAddress(), objectCode);
        }
    }

    private void generateForwardReferenceCorrections() {

        Map<String, List<ForwardReference>> referencesMap =
                passOneResult.getResolvedSymbolReferences();

        for (Map.Entry<String, List<ForwardReference>> entry :
                referencesMap.entrySet()) {

            for (ForwardReference reference : entry.getValue()) {

                int address = reference.getAddress();

                String finalCode = objectCodes.get(address);

                if (finalCode == null || finalCode.isEmpty()) {
                    continue;
                }

                SourceLine source = reference.getSourceline();

                if (source == null || source.opcode == null) {
                    continue;
                }

                String initialCode =
                        createInitialForwardCode(source, finalCode);

                if (initialCode == null) {
                    continue;
                }

                objectCodes.put(address, initialCode);

                correctionTextRecords.add(
                        createCorrectionTextRecord(address, finalCode)
                );
            }
        }
    }

    private String createInitialForwardCode(
            SourceLine source,
            String finalCode) {

        String opcode = source.opcode.trim().toUpperCase();

        if (opcode.equals("WORD")) {
            return "000000";
        }

        if (opcode.startsWith("+") && finalCode.length() == 8) {
            return finalCode.substring(0, 3) + "00000";
        }

        if (opcode.startsWith("&") && finalCode.length() == 6) {
            return finalCode.substring(0, 3) + "000";
        }

        if (finalCode.length() == 6) {
            return finalCode.substring(0, 3) + "000";
        }

        return null;
    }

    private String createCorrectionTextRecord(
            int address,
            String objectCode) {

        int length = objectCode.length() / 2;

        return String.format(
                "T%06X%02X%s",
                address,
                length,
                objectCode
        );
    }

    private Addressing parseAddressing(String operand) {

        String value = operand.trim();

        int ni = 3;

        if (value.startsWith("#")) {
            ni = 1;
            value = value.substring(1).trim();

        } else if (value.startsWith("@")) {
            ni = 2;
            value = value.substring(1).trim();
        }

        boolean indexed = false;

        if (value.toUpperCase().endsWith(",X")) {
            indexed = true;
            value = value.substring(
                    0,
                    value.length() - 2
            ).trim();
        }

        return new Addressing(value, ni, indexed);
    }

    private int getTargetAddress(String operand) {

        String value = operand.trim();

        if (value.startsWith("=")) {

            LiteralEntry literal =
                    passOneResult.getLiteralTable().getLiteral(value);

            if (literal == null || !literal.isPlaced()) {
                throw new IllegalArgumentException(
                        "Literal not found or not placed: " + value
                );
            }

            return literal.getAddress();
        }

        SymbolEntry symbol =
                passOneResult.getSymbolTable().getSymbol(
                        value.toUpperCase()
                );

        if (symbol == null || !symbol.isDefined()) {
            throw new IllegalArgumentException(
                    "Undefined symbol: " + value
            );
        }

        return symbol.getAddress();
    }

    private int getRegister(String name) {

        Integer value =
                REGISTERS.get(name.trim().toUpperCase());

        if (value == null) {
            throw new IllegalArgumentException(
                    "Unknown register: " + name
            );
        }

        return value;
    }

    private boolean isNumeric(String value) {

        return value != null
                && (value.matches("[+-]?\\d+")
                || value.matches("0[xX][0-9A-Fa-f]+"));
    }

    private int parseNumber(String value) {

        String number = value.trim();

        if (number.startsWith("0x")
                || number.startsWith("0X")) {

            return Integer.parseInt(
                    number.substring(2),
                    16
            );
        }

        return Integer.parseInt(number);
    }

    private String hex(int value, int digits) {

        return String.format(
                "%0" + digits + "X",
                value
        );
    }

    public List<String> getModificationRecords() {
        return modificationRecords;
    }

    public List<String> getCorrectionTextRecords() {
        return correctionTextRecords;
    }

    public List<String> getErrors() {
        return errors;
    }

    public Map<Integer, String> getObjectCodes() {
        return objectCodes;
    }

    private static class Addressing {

        String operand;
        int ni;
        boolean indexed;

        Addressing(String operand, int ni, boolean indexed) {
            this.operand = operand;
            this.ni = ni;
            this.indexed = indexed;
        }
    }
}
