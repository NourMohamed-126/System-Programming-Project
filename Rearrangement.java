
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Rearrangement {

    public List<SourceLine> rearrangedLines = new ArrayList<>();
    public List<String> reportLines = new ArrayList<>();

    private static final List<String> FMT1 =
            Arrays.asList("FIX", "FLOAT", "NORM");

    private static final List<String> FMT2 =
            Arrays.asList(
                    "ADDR", "CLEAR", "COMPR", "DIVR", "MULR",
                    "RMO", "SHIFTL", "SHIFTR", "SUBR", "SVC", "TIXR"
            );

    private static final List<String> FMT5 =
            Arrays.asList("ADDK", "SUBK");

    private static final List<String> DIRECTIVES =
            Arrays.asList(
                    "START", "END", "LTORG", "RESW",
                    "RESB", "WORD", "BYTE"
            );

    public void run(List<SourceLine> original) {

        rearrangedLines = new ArrayList<>(original);
        reportLines.clear();

        List<Integer> originalAddresses = getAddresses(original);
        List<Integer> movedLineNums = new ArrayList<>();

        for (SourceLine line : original) {

            if (!isMovableVariable(line)) {
                continue;
            }

            List<Integer> testMoveSet =
                    new ArrayList<>(movedLineNums);

            testMoveSet.add(line.lineNum);

            List<SourceLine> trial =
                    buildOrder(original, testMoveSet);

            List<Integer> trialAddresses =
                    getAddresses(trial);

            String blocker = checkIfOutOfRange(
                    original,
                    originalAddresses,
                    trial,
                    trialAddresses,
                    line.label
            );

            if (blocker == null) {

                movedLineNums.add(line.lineNum);
                rearrangedLines = trial;

                reportLines.add(line.label + " : MOVED");

            } else {

                reportLines.add(
                        line.label + " : NOT MOVED (blocked by "
                                + blocker + ")"
                );
            }
        }
    }

    public void saveRearrangedFile(String outPath)
            throws IOException {

        List<String> text = new ArrayList<>();

        for (SourceLine line : rearrangedLines) {
            text.add(line.raw);
        }

        Files.write(Path.of(outPath), text);
    }

    public String getTraceReport() {

        StringBuilder sb = new StringBuilder();

        sb.append("--- R1 Rearrangement Report ---\n");

        if (reportLines.isEmpty()) {
            sb.append("No movable variables.\n");
        } else {
            for (String report : reportLines) {
                sb.append(report).append("\n");
            }
        }

        return sb.toString();
    }

    private boolean isMovableVariable(SourceLine line) {

        if (line.skip || !line.hasLabel()
                || line.opcode == null) {
            return false;
        }

        String opcode = line.opcode.trim().toUpperCase();

        if (opcode.equals("RESW")
                || opcode.equals("RESB")
                || opcode.equals("BYTE")) {
            return true;
        }

        if (opcode.equals("WORD")) {
            return line.operand != null
                    && line.operand.trim().matches("[+-]?\\d+");
        }

        return false;
    }

    private List<SourceLine> buildOrder(
            List<SourceLine> source,
            List<Integer> moveNums) {

        List<SourceLine> result = new ArrayList<>();

        SourceLine start = null;

        List<SourceLine> moved = new ArrayList<>();
        List<SourceLine> rest = new ArrayList<>();

        for (SourceLine line : source) {

            String opcode = line.opcode == null
                    ? ""
                    : line.opcode.trim().toUpperCase();

            if (!line.skip && opcode.equals("START")) {
                start = line;

            } else if (moveNums.contains(line.lineNum)) {
                moved.add(line);

            } else {
                rest.add(line);
            }
        }

        if (start != null) {
            result.add(start);
        }

        result.addAll(moved);
        result.addAll(rest);

        return result;
    }

    private String checkIfOutOfRange(
            List<SourceLine> original,
            List<Integer> originalAddresses,
            List<SourceLine> trial,
            List<Integer> trialAddresses,
            String varName) {

        int originalVarAddr =
                findSymbolAddr(original, originalAddresses, varName);

        int trialVarAddr =
                findSymbolAddr(trial, trialAddresses, varName);

        if (originalVarAddr == -1 || trialVarAddr == -1) {
            return null;
        }

        for (int i = 0; i < trial.size(); i++) {

            SourceLine line = trial.get(i);

            if (!isFormat3(line)) {
                continue;
            }

            if (!varName.equalsIgnoreCase(
                    cleanOperand(line.operand))) {
                continue;
            }

            int originalIndex =
                    findIndexByLineNum(original, line.lineNum);

            if (originalIndex == -1) {
                continue;
            }

            int originalDisp =
                    originalVarAddr
                            - (originalAddresses.get(originalIndex) + 3);

            int trialDisp =
                    trialVarAddr
                            - (trialAddresses.get(i) + 3);

            boolean wasValid =
                    originalDisp >= -2048 && originalDisp <= 2047;

            boolean nowValid =
                    trialDisp >= -2048 && trialDisp <= 2047;

            if (wasValid && !nowValid) {

                return "Line " + line.lineNum
                        + " (" + line.raw.trim() + ")";
            }
        }

        return null;
    }

    private List<Integer> getAddresses(List<SourceLine> lines) {

        List<Integer> addresses = new ArrayList<>();

        int loc = 0;

        for (SourceLine line : lines) {

            addresses.add(loc);

            if (line.skip) {
                continue;
            }

            String opcode = line.opcode == null
                    ? ""
                    : line.opcode.trim().toUpperCase();

            if (opcode.equals("START")) {

                loc = parseHex(line.operand);
                addresses.set(addresses.size() - 1, loc);

                continue;
            }

            if (opcode.equals("LTORG")
                    || opcode.equals("END")) {

                // يتم حجز مساحة الـ Literals بواسطة PassOne.
                // لا نحسبها هنا مرة ثانية حتى لا تتكرر المساحة.

                continue;
            }

            loc += getSize(line);
        }

        return addresses;
    }

    private int findSymbolAddr(
            List<SourceLine> lines,
            List<Integer> addresses,
            String name) {

        for (int i = 0; i < lines.size(); i++) {

            SourceLine line = lines.get(i);

            if (!line.skip
                    && line.label != null
                    && line.opcode != null
                    && name.equalsIgnoreCase(line.label)
                    && !line.opcode.equalsIgnoreCase("START")) {

                return addresses.get(i);
            }
        }

        return -1;
    }

    private int findIndexByLineNum(
            List<SourceLine> lines,
            int lineNum) {

        for (int i = 0; i < lines.size(); i++) {

            if (lines.get(i).lineNum == lineNum) {
                return i;
            }
        }

        return -1;
    }

    private boolean isFormat3(SourceLine line) {

        if (line.skip || line.opcode == null
                || line.opcode.isEmpty()) {
            return false;
        }

        String opcode = line.opcode.trim().toUpperCase();

        if (opcode.startsWith("+") || opcode.startsWith("&")) {
            return false;
        }

        if (DIRECTIVES.contains(opcode)
                || FMT1.contains(opcode)
                || FMT2.contains(opcode)
                || FMT5.contains(opcode)) {
            return false;
        }

        return AssemblyReader.MNEMONICS.contains(opcode);
    }

    private String cleanOperand(String operand) {

        if (operand == null || operand.isEmpty()) {
            return "";
        }

        String value = operand.trim();

        if (value.startsWith("=")) {
            return "";
        }

        if (value.startsWith("#") || value.startsWith("@")) {
            value = value.substring(1).trim();
        }

        int comma = value.indexOf(',');

        if (comma != -1) {
            value = value.substring(0, comma).trim();
        }

        if (value.matches("[+-]?\\d+")) {
            return "";
        }

        return value;
    }

    public int getSize(SourceLine line) {

        if (line.opcode == null) {
            return 0;
        }

        String opcode = line.opcode.trim().toUpperCase();

        if (opcode.startsWith("+")) {
            return 4;
        }

        if (opcode.startsWith("&")) {
            return 3;
        }

        if (FMT1.contains(opcode)) {
            return 1;
        }

        if (FMT2.contains(opcode)) {
            return 2;
        }

        if (FMT5.contains(opcode)) {
            return 3;
        }

        if (opcode.equals("WORD")) {
            return 3;
        }

        if (opcode.equals("RESW")) {
            return 3 * parseDec(line.operand);
        }

        if (opcode.equals("RESB")) {
            return parseDec(line.operand);
        }

        if (opcode.equals("BYTE")) {
            return getLiteralSize(line.operand);
        }

        if (DIRECTIVES.contains(opcode)) {
            return 0;
        }

        return 3;
    }

    private int getLiteralSize(String literal) {

        if (literal == null) {
            throw new IllegalArgumentException("Null literal");
        }

        String value = literal.trim();

        if (value.startsWith("=")) {
            value = value.substring(1).trim();
        }

        if (value.length() < 3
                || value.charAt(1) != '\''
                || value.charAt(value.length() - 1) != '\'') {

            throw new IllegalArgumentException(
                    "Invalid literal: " + literal
            );
        }

        char type = Character.toUpperCase(value.charAt(0));

        String body =
                value.substring(2, value.length() - 1);

        if (type == 'C') {
            return body.length();
        }

        if (type == 'X') {

            if (body.isEmpty() || body.length() % 2 != 0) {
                throw new IllegalArgumentException(
                        "Hex literal must contain an even number of digits: "
                                + literal
                );
            }

            if (!body.matches("[0-9A-Fa-f]+")) {
                throw new IllegalArgumentException(
                        "Invalid hexadecimal literal: " + literal
                );
            }

            return body.length() / 2;
        }

        throw new IllegalArgumentException(
                "Unknown literal type: " + literal
        );
    }

    private int parseHex(String value) {

        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing START address"
            );
        }

        try {
            return Integer.parseInt(value.trim(), 16);

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "Invalid START address: " + value
            );
        }
    }

    private int parseDec(String value) {

        if (value == null || !value.trim().matches("\\d+")) {
            throw new IllegalArgumentException(
                    "Invalid decimal value: " + value
            );
        }

        try {
            return Integer.parseInt(value.trim());

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "Decimal value out of range: " + value
            );
        }
    }
}
