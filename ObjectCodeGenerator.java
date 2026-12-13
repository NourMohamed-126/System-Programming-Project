import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ObjectCodeGenerator {

    private static final int MASK_FORMAT4 = 0x01F;
    private static final int MASK_FORMAT6 = 0x00F;
    private static final int MASK_WORD    = 0x03F;

    private enum Kind { FORMAT3, FORMAT4, FORMAT6, WORD }

    private final PassOneResult passOneResult;

    private final List<ObjItem> items;
    private final Map<Integer, String> objectCodes;   // code as first written (dummy zeros for fwd refs)
    private final List<String> errors;

    private final Map<String, List<PendingRef>> pendingSymbols;
    private final Map<String, List<PendingRef>> pendingLiterals;
    private final Set<String> emittedLiterals;
    private List<LiteralEntry> literalsByAddress;

    private int firstExecutableAddress;

    private static final Map<String, Integer> REGISTERS = new LinkedHashMap<>();

    private static final Set<String> FORMAT5_REGISTERS =
            new HashSet<>(Arrays.asList("A", "X", "L", "B", "S", "T"));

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
        this.items = new ArrayList<>();
        this.objectCodes = new java.util.TreeMap<>();
        this.errors = new ArrayList<>();
        this.pendingSymbols = new LinkedHashMap<>();
        this.pendingLiterals = new LinkedHashMap<>();
        this.emittedLiterals = new HashSet<>();
        this.literalsByAddress = new ArrayList<>();
        this.firstExecutableAddress = -1;
    }


    public List<ObjItem> generate() {

        items.clear();
        objectCodes.clear();
        errors.clear();
        pendingSymbols.clear();
        pendingLiterals.clear();
        emittedLiterals.clear();
        firstExecutableAddress = -1;

        literalsByAddress = new ArrayList<>();
        for (LiteralEntry literal :
                passOneResult.getLiteralTable().getAllLiterals()) {

            if (!literal.isPlaced()) {
                errors.add("Literal was not placed: " + literal.getText());
                continue;
            }
            literalsByAddress.add(literal);
        }
        literalsByAddress.sort(
                Comparator.comparingInt(LiteralEntry::getAddress));

        List<IntermediateLine> active = new ArrayList<>();
        for (IntermediateLine line : passOneResult.getIntermediateLines()) {
            SourceLine source = line.getSourceLine();
            if (source == null || source.skip) {
                continue;
            }
            active.add(line);
        }

        for (int i = 0; i < active.size(); i++) {

            IntermediateLine line = active.get(i);
            SourceLine source = line.getSourceLine();

            String raw = source.opcode == null
                    ? "" : source.opcode.trim().toUpperCase();
            String mnemonic = stripPrefix(raw);

            // A symbol is defined when its label is reached, i.e. before the
            // labeled statement is assembled.
            resolveSymbolsUpTo(line.getAddress());

            boolean hasErrors = !line.getErrors().isEmpty();
            if (hasErrors) {
                errors.addAll(line.getErrors());
            }

            if (mnemonic.equals("LTORG")) {
                int next = (i + 1 < active.size())
                        ? active.get(i + 1).getAddress()
                        : Integer.MAX_VALUE;
                placePool(next);
                continue;
            }

            if (mnemonic.equals("END")) {
                placePool(Integer.MAX_VALUE);
                continue;
            }

            if (mnemonic.equals("START")) {
                continue;
            }

            if (firstExecutableAddress < 0 && OpcodeTable.contains(mnemonic)) {
                firstExecutableAddress = line.getAddress();
            }

            if (hasErrors) {
                continue;
            }

            try {
                generateLine(line, raw, mnemonic);
            } catch (Exception e) {
                errors.add("Line " + source.lineNum + ": " + e.getMessage());
            }
        }

        finish();

        return items;
    }

    private void finish() {

        resolveSymbolsUpTo(Integer.MAX_VALUE);

        for (Map.Entry<String, List<PendingRef>> entry :
                pendingSymbols.entrySet()) {
            errors.add("Undefined symbol at END: " + entry.getKey()
                    + " (first referenced at line "
                    + entry.getValue().get(0).lineNum + ")");
        }

        for (Map.Entry<String, List<PendingRef>> entry :
                pendingLiterals.entrySet()) {
            errors.add("Literal was never placed: " + entry.getKey()
                    + " (first referenced at line "
                    + entry.getValue().get(0).lineNum + ")");
        }
    }


    private void generateLine(IntermediateLine line, String raw, String mnemonic) {

        SourceLine source = line.getSourceLine();
        int address = line.getAddress();

        boolean extended = raw.startsWith("+");
        boolean format6 = raw.startsWith("&");

        switch (mnemonic) {

            case "RESW":
            case "RESB":
                return;

            case "BYTE":
                if (extended || format6) {
                    throw new IllegalArgumentException(
                            "A prefix is not allowed on BYTE");
                }
                emit(address, generateByte(source.operand), 0);
                return;

            case "WORD":
                if (extended || format6) {
                    throw new IllegalArgumentException(
                            "A prefix is not allowed on WORD");
                }
                generateWord(source.operand, address, source.lineNum);
                return;

            default:
                break;
        }

        Integer format = OpcodeTable.getFormat(mnemonic);
        Integer opcodeValue = OpcodeTable.getOpcode(mnemonic);

        if (format == null || opcodeValue == null) {
            throw new IllegalArgumentException(
                    "Unknown instruction: " + mnemonic);
        }

        if ((extended || format6) && format != 3) {
            throw new IllegalArgumentException(
                    "A prefix (+ or &) is not allowed on a format "
                            + format + " instruction");
        }

        if (format6) {
            generateFormat6(opcodeValue, source.operand,
                    address, source.lineNum);
            return;
        }

        if (extended) {
            generateFormat4(opcodeValue, source.operand,
                    address, source.lineNum);
            return;
        }

        switch (format) {

            case 1:
                emit(address, hex(opcodeValue, 2), 0);
                return;

            case 2:
                emit(address,
                        generateFormat2(opcodeValue, source.operand), 0);
                return;

            case 3:
                generateFormat3(opcodeValue, source.operand,
                        address, source.lineNum);
                return;

            case 5:
                emit(address,
                        generateFormat5(opcodeValue, source.operand), 0);
                return;

            default:
                throw new IllegalArgumentException(
                        "Invalid instruction format: " + format);
        }
    }


    private String generateFormat2(int opcode, String operand) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing Format 2 operand");
        }

        String[] parts = operand.trim().toUpperCase().split(",");

        int r1;
        int r2 = 0;

        if (opcode == 0xB0) {                       // SVC

            if (parts.length != 1) {
                throw new IllegalArgumentException(
                        "SVC requires one service number");
            }

            int service = parseNumber(parts[0]);

            if (service < 0 || service > 15) {
                throw new IllegalArgumentException("Invalid SVC number");
            }

            return hex(opcode, 2) + hex(service << 4, 2);
        }

        if (parts.length == 1) {

            r1 = getRegister(parts[0]);

        } else if (parts.length == 2) {

            r1 = getRegister(parts[0]);

            if (opcode == 0xA4 || opcode == 0xA8) {   // SHIFTL / SHIFTR

                int shift = parseNumber(parts[1]);

                if (shift < 1 || shift > 16) {
                    throw new IllegalArgumentException(
                            "Shift amount must be between 1 and 16");
                }

                r2 = shift - 1;

            } else {
                r2 = getRegister(parts[1]);
            }

        } else {
            throw new IllegalArgumentException("Invalid Format 2 operands");
        }

        return hex(opcode, 2) + hex((r1 << 4) | r2, 2);
    }


    private void generateFormat3(
            int opcode,
            String operand,
            int address,
            int lineNum) {

        if (operand == null || operand.trim().isEmpty()) {

            if (opcode == 0x4C) {                       // RSUB
                emit(address, hex(opcode | 3, 2) + "0000", 0);
                return;
            }

            throw new IllegalArgumentException("Missing operand");
        }

        Addressing a = parseAddressing(operand);

        if (isNumeric(a.operand)) {

            int value = parseNumber(a.operand);

            if (value < 0 || value > 0xFFF) {
                throw new IllegalArgumentException(
                        "Format 3 constant is out of range (0..4095)");
            }

            int second = ((a.indexed ? 1 : 0) << 7) | ((value >> 8) & 0x0F);

            emit(address,
                    hex(opcode | a.ni, 2)
                            + hex(second, 2)
                            + hex(value & 0xFF, 2),
                    0);
            return;
        }

        Target target = lookupTarget(a.operand, address);

        if (target.forward) {

            emit(address, format3Code(opcode, a, address, null), 0);

            addPending(target, new PendingRef(
                    Kind.FORMAT3, address, lineNum, opcode, a));

        } else {

            emit(address,
                    format3Code(opcode, a, address, target.address), 0);
        }
    }

    private String format3Code(int opcode, Addressing a, int address, Integer target) {

        int x = a.indexed ? 1 : 0;
        int first = opcode | a.ni;

        if (target == null) {
            return hex(first, 2) + hex((x << 7) | 0x20, 2) + "00";
        }

        int displacement = target - (address + 3);

        if (displacement < -2048 || displacement > 2047) {
            throw new IllegalArgumentException(
                    "Format 3 displacement out of range ("
                            + displacement + "); use extended format");
        }

        displacement &= 0xFFF;

        int second = (x << 7) | 0x20 | ((displacement >> 8) & 0x0F);

        return hex(first, 2) + hex(second, 2) + hex(displacement & 0xFF, 2);
    }


    private void generateFormat4(int opcode, String operand, int address, int lineNum) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing Format 4 operand");
        }

        Addressing a = parseAddressing(operand);

        if (isNumeric(a.operand)) {

            emit(address,
                    format4Code(opcode, a, parseNumber(a.operand)), 0);
            return;
        }

        Target target = lookupTarget(a.operand, address);

        if (target.forward) {

            emit(address, format4Code(opcode, a, null), 0);

            addPending(target, new PendingRef(
                    Kind.FORMAT4, address, lineNum, opcode, a));

        } else {

            emit(address,
                    format4Code(opcode, a, target.address), MASK_FORMAT4);
        }
    }

    private String format4Code(int opcode, Addressing a, Integer target) {

        int value = (target == null) ? 0 : target;

        if (value < 0 || value > 0xFFFFF) {
            throw new IllegalArgumentException(
                    "Format 4 address is out of range");
        }

        int first = opcode | a.ni;

        int second = (a.indexed ? 0x80 : 0)
                | 0x10
                | ((value >> 16) & 0x0F);

        return hex(first, 2) + hex(second, 2) + hex(value & 0xFFFF, 4);
    }


    private String generateFormat5(int opcode, String operand) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing Format 5 operands");
        }

        String[] parts = operand.trim().toUpperCase().split(",");

        if (parts.length != 2) {
            throw new IllegalArgumentException(
                    "Format 5 requires Register,Constant");
        }

        String registerName = parts[0].trim();

        if (!FORMAT5_REGISTERS.contains(registerName)) {
            throw new IllegalArgumentException(
                    "Format 5 register must be A, X, L, B, S or T: "
                            + registerName);
        }

        int constant = parseNumber(parts[1]);

        if (constant < 0 || constant > 255) {
            throw new IllegalArgumentException(
                    "Format 5 constant must be between 0 and 255");
        }

        // opcode | reg(4) 0000(4) | constant(8)   e.g. ADDK X,5 -> F81005
        return hex(opcode, 2)
                + hex(getRegister(registerName), 1)
                + "0"
                + hex(constant, 2);
    }

    // Format 6 (&INSTRUCTION)

    private void generateFormat6(int opcode, String operand, int address, int lineNum) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing Format 6 operand");
        }

        String value = operand.trim();

        if (value.startsWith("#")
                || value.startsWith("@")
                || value.toUpperCase().endsWith(",X")) {
            throw new IllegalArgumentException(
                    "Format 6 does not allow #, @ or ,X");
        }

        if (isNumeric(value)) {

            emit(address, format6Code(opcode, parseNumber(value)), 0);
            return;
        }

        Target target = lookupTarget(value, address);

        if (target.forward) {

            emit(address, format6Code(opcode, null), 0);

            addPending(target, new PendingRef(
                    Kind.FORMAT6, address, lineNum, opcode, null));

        } else {

            emit(address,
                    format6Code(opcode, target.address), MASK_FORMAT6);
        }
    }

    private String format6Code(int opcode, Integer target) {

        int value = (target == null) ? 0 : target;

        if (value < 0 || value > 0xFFFF) {
            throw new IllegalArgumentException(
                    "Format 6 address above FFFF");
        }

        return hex(opcode, 2) + hex(value, 4);
    }


    private String generateByte(String operand) {

        if (operand == null || operand.trim().length() < 3) {
            throw new IllegalArgumentException("Invalid BYTE operand");
        }

        String value = operand.trim();

        if (value.charAt(1) != '\''
                || value.charAt(value.length() - 1) != '\'') {
            throw new IllegalArgumentException("Invalid BYTE syntax");
        }

        char type = Character.toUpperCase(value.charAt(0));

        String content = value.substring(2, value.length() - 1);

        if (type == 'C') {

            if (content.isEmpty()) {
                throw new IllegalArgumentException("Empty BYTE C'...'");
            }

            StringBuilder result = new StringBuilder();

            for (char c : content.toCharArray()) {
                result.append(hex((int) c, 2));
            }

            return result.toString();
        }

        if (type == 'X') {

            if (!content.matches("[0-9A-Fa-f]+")) {
                throw new IllegalArgumentException(
                        "Invalid hexadecimal BYTE");
            }

            if (content.length() % 2 != 0) {
                throw new IllegalArgumentException(
                        "Odd number of hex digits in X'" + content + "'");
            }

            return content.toUpperCase();
        }

        throw new IllegalArgumentException("Unknown BYTE type");
    }

    private void generateWord(String operand, int address, int lineNum) {

        if (operand == null || operand.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing WORD operand");
        }

        String value = operand.trim();

        if (isNumeric(value)) {

            int number = parseNumber(value);

            if (number < -0x800000 || number > 0xFFFFFF) {
                throw new IllegalArgumentException(
                        "WORD value is out of range");
            }

            emit(address, hex(number & 0xFFFFFF, 6), 0);
            return;
        }

        Target target = lookupTarget(value, address);

        if (target.forward) {

            emit(address, "000000", 0);

            addPending(target, new PendingRef(
                    Kind.WORD, address, lineNum, 0, null));

        } else {

            emit(address, wordCode(target.address), MASK_WORD);
        }
    }

    private String wordCode(int value) {

        if (value < 0 || value > 0xFFFFFF) {
            throw new IllegalArgumentException("WORD value is out of range");
        }

        return hex(value, 6);
    }

    private String literalCode(String text) {

        if (text == null || text.length() < 4) {
            errors.add("Invalid literal: " + text);
            return null;
        }

        char type = Character.toUpperCase(text.charAt(1));
        String value = text.substring(3, text.length() - 1);

        if (type == 'C') {

            StringBuilder result = new StringBuilder();

            for (char c : value.toCharArray()) {
                result.append(hex((int) c, 2));
            }

            return result.toString();
        }

        if (type == 'X') {

            if (!value.matches("[0-9A-Fa-f]+")) {
                errors.add("Invalid hexadecimal literal: " + text);
                return null;
            }

            if (value.length() % 2 != 0) {
                errors.add("Odd number of hex digits in literal: " + text);
                return null;
            }

            return value.toUpperCase();
        }

        errors.add("Unknown literal type: " + text);
        return null;
    }


    private Target lookupTarget(String operand, int referenceAddress) {

        String value = operand.trim();
        Target target = new Target();

        if (value.startsWith("=")) {

            LiteralEntry literal =
                    passOneResult.getLiteralTable().getLiteral(value);

            if (literal == null || !literal.isPlaced()) {
                throw new IllegalArgumentException(
                        "Literal not found or not placed: " + value);
            }

            target.literal = true;
            target.key = literal.getText();
            target.address = literal.getAddress();
            // Literals are always "forward" until their pool is reached.
            target.forward = literal.getAddress() > referenceAddress;
            return target;
        }

        target.key = value.toUpperCase();

        SymbolEntry symbol =
                passOneResult.getSymbolTable().getSymbol(target.key);

        if (symbol == null || !symbol.isDefined()) {
            // never defined: dummy zeros now, error at END
            target.forward = true;
            target.address = -1;
            return target;
        }

        target.address = symbol.getAddress();
        target.forward = symbol.getAddress() > referenceAddress;
        return target;
    }

    private void addPending(Target target, PendingRef ref) {

        Map<String, List<PendingRef>> map =
                target.literal ? pendingLiterals : pendingSymbols;

        map.computeIfAbsent(target.key, k -> new ArrayList<>()).add(ref);
    }

    private void resolveSymbolsUpTo(int limit) {

        List<String> ready = new ArrayList<>();

        for (String name : pendingSymbols.keySet()) {

            SymbolEntry symbol =
                    passOneResult.getSymbolTable().getSymbol(name);

            if (symbol != null
                    && symbol.isDefined()
                    && symbol.getAddress() <= limit) {
                ready.add(name);
            }
        }

        ready.sort(Comparator.comparingInt(name ->
                passOneResult.getSymbolTable()
                        .getSymbol(name).getAddress()));

        for (String name : ready) {

            int symbolAddress = passOneResult.getSymbolTable()
                    .getSymbol(name).getAddress();

            items.add(ObjItem.flush());

            for (PendingRef ref : pendingSymbols.remove(name)) {
                writeCorrection(ref, symbolAddress);
            }
        }
    }

    private void placePool(int nextAddress) {

        List<LiteralEntry> pool = new ArrayList<>();

        for (LiteralEntry literal : literalsByAddress) {
            if (!emittedLiterals.contains(literal.getText())
                    && literal.getAddress() < nextAddress) {
                pool.add(literal);
            }
        }

        if (pool.isEmpty()) {
            return;
        }

        for (LiteralEntry literal : pool) {

            emittedLiterals.add(literal.getText());

            String code = literalCode(literal.getText());

            if (code != null) {
                emit(literal.getAddress(), code, 0);
            }
        }

        items.add(ObjItem.flush());

        for (LiteralEntry literal : pool) {

            List<PendingRef> refs = pendingLiterals.remove(literal.getText());

            if (refs == null) {
                continue;
            }

            for (PendingRef ref : refs) {
                writeCorrection(ref, literal.getAddress());
            }
        }
    }

    private void writeCorrection(PendingRef ref, int targetAddress) {

        try {

            String code;
            int mask;

            switch (ref.kind) {

                case FORMAT3:
                    code = format3Code(ref.opcode, ref.addressing,
                            ref.address, targetAddress);
                    mask = 0;
                    break;

                case FORMAT4:
                    code = format4Code(ref.opcode, ref.addressing,
                            targetAddress);
                    mask = MASK_FORMAT4;
                    break;

                case FORMAT6:
                    code = format6Code(ref.opcode, targetAddress);
                    mask = MASK_FORMAT6;
                    break;

                default:
                    code = wordCode(targetAddress);
                    mask = MASK_WORD;
                    break;
            }

            items.add(ObjItem.correction(ref.address, code, mask));

        } catch (IllegalArgumentException e) {

            errors.add("Line " + ref.lineNum + ": " + e.getMessage()
                    + " (no correction written)");
        }
    }


    private void emit(int address, String code, int mask) {

        if (code == null || code.isEmpty()) {
            return;
        }

        items.add(ObjItem.data(address, code, mask));
        objectCodes.put(address, code);
    }

    private String stripPrefix(String opcode) {

        if (opcode.startsWith("+") || opcode.startsWith("&")) {
            return opcode.substring(1);
        }

        return opcode;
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
            value = value.substring(0, value.length() - 2).trim();
        }

        return new Addressing(value, ni, indexed);
    }

    private int getRegister(String name) {

        Integer value = REGISTERS.get(name.trim().toUpperCase());

        if (value == null) {
            throw new IllegalArgumentException("Unknown register: " + name);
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

        try {

            if (number.startsWith("0x") || number.startsWith("0X")) {
                return Integer.parseInt(number.substring(2), 16);
            }

            return Integer.parseInt(number);

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad number: " + number);
        }
    }

    private String hex(int value, int digits) {
        return String.format("%0" + digits + "X", value);
    }




    public List<ObjItem> getItems() {
        return items;
    }

    /** Object code as first written (dummy zeros for forward references). */
    public Map<Integer, String> getObjectCodes() {
        return objectCodes;
    }

    public List<String> getErrors() {
        return errors;
    }

    /** Address of the first executable instruction, or -1 if there is none. */
    public int getFirstExecutableAddress() {
        return firstExecutableAddress;
    }

    // ------------------------------------------------------------------
    // Small data classes
    // ------------------------------------------------------------------

    private static class Addressing {

        final String operand;
        final int ni;
        final boolean indexed;

        Addressing(String operand, int ni, boolean indexed) {
            this.operand = operand;
            this.ni = ni;
            this.indexed = indexed;
        }
    }

    private static class Target {

        String key;
        int address;
        boolean forward;
        boolean literal;
    }

    private static class PendingRef {

        final Kind kind;
        final int address;
        final int lineNum;
        final int opcode;
        final Addressing addressing;

        PendingRef(Kind kind, int address, int lineNum,
                   int opcode, Addressing addressing) {
            this.kind = kind;
            this.address = address;
            this.lineNum = lineNum;
            this.opcode = opcode;
            this.addressing = addressing;
        }
    }
}