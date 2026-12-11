import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Rearrangement {

    public List<SourceLine> rearrangedLines = new ArrayList<>();
    public List<String> reportLines = new ArrayList<>();

    private static final List<String> FMT1 = Arrays.asList("FIX", "FLOAT", "NORM");
    private static final List<String> FMT2 = Arrays.asList(
            "ADDR", "CLEAR", "COMPR", "DIVR", "MULR", "RMO", "SHIFTL", "SHIFTR", "SUBR", "SVC", "TIXR"
    );
    private static final List<String> FMT5 = Arrays.asList("ADDK", "SUBK");

    public void run(List<SourceLine> original) {
        rearrangedLines = new ArrayList<>(original);
        reportLines.clear();

        List<Integer> origAddrs = getAddresses(original);
        List<Integer> movedLineNums = new ArrayList<>();

        for (SourceLine line : original) {
            if (!isMovableVariable(line)) continue;

            List<Integer> testMoveSet = new ArrayList<>(movedLineNums);
            testMoveSet.add(line.lineNum);

            List<SourceLine> trial = buildOrder(original, testMoveSet);
            List<Integer> trialAddrs = getAddresses(trial);

            String blocker = checkIfOutOfRange(original, origAddrs, trial, trialAddrs, line.label);

            if (blocker == null) {
                movedLineNums.add(line.lineNum);
                rearrangedLines = trial;
                reportLines.add(line.label + " : MOVED");
            } else {
                reportLines.add(line.label + " : NOT MOVED (blocked by " + blocker + ")");
            }
        }
    }

    public void saveRearrangedFile(String outPath) throws IOException {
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
            for (String r : reportLines) {
                sb.append(r).append("\n");
            }
        }
        return sb.toString();
    }

    private boolean isMovableVariable(SourceLine line) {
        if (line.skip || !line.hasLabel()) return false;
        if (line.opcode.equals("RESW") || line.opcode.equals("RESB") || line.opcode.equals("BYTE")) {
            return true;
        }
        if (line.opcode.equals("WORD")) {
            return line.operand.trim().matches("[+-]?\\d+");
        }
        return false;
    }

    private List<SourceLine> buildOrder(List<SourceLine> source, List<Integer> moveNums) {
        List<SourceLine> result = new ArrayList<>();
        SourceLine start = null;
        List<SourceLine> moved = new ArrayList<>();
        List<SourceLine> rest = new ArrayList<>();

        for (SourceLine line : source) {
            if (!line.skip && line.opcode.equals("START")) {
                start = line;
            } else if (moveNums.contains(line.lineNum)) {
                moved.add(line);
            } else {
                rest.add(line);
            }
        }

        if (start != null) result.add(start);
        result.addAll(moved);
        result.addAll(rest);
        return result;
    }

    private String checkIfOutOfRange(List<SourceLine> orig, List<Integer> origAddrs,
                                     List<SourceLine> trial, List<Integer> trialAddrs,
                                     String varName) {
        int origVarAddr = findSymbolAddr(orig, origAddrs, varName);
        int trialVarAddr = findSymbolAddr(trial, trialAddrs, varName);
        if (origVarAddr == -1 || trialVarAddr == -1) return null;

        for (int i = 0; i < trial.size(); i++) {
            SourceLine line = trial.get(i);
            if (!isFormat3(line)) continue;
            if (!varName.equals(cleanOperand(line.operand))) continue;

            int origIdx = findIndexByLineNum(orig, line.lineNum);
            if (origIdx == -1) continue;

            int origDisp = origVarAddr - (origAddrs.get(origIdx) + 3);
            int trialDisp = trialVarAddr - (trialAddrs.get(i) + 3);

            boolean wasOk = (origDisp >= -2048 && origDisp <= 2047);
            boolean nowOk = (trialDisp >= -2048 && trialDisp <= 2047);

            if (wasOk && !nowOk) {
                return "Line " + line.lineNum + " (" + line.raw.trim() + ")";
            }
        }
        return null;
    }

    private List<Integer> getAddresses(List<SourceLine> lines) {
        List<Integer> addrs = new ArrayList<>();
        int loc = 0;
        List<String> pendingLiterals = new ArrayList<>();

        for (SourceLine line : lines) {
            addrs.add(loc);
            if (line.skip) continue;

            if (line.opcode.equals("START")) {
                loc = parseHex(line.operand);
                addrs.set(addrs.size() - 1, loc);
                continue;
            }

            if (line.operand != null && line.operand.trim().startsWith("=")) {
                String lit = line.operand.trim();
                if (!pendingLiterals.contains(lit)) {
                    pendingLiterals.add(lit);
                }
            }

            if (line.opcode.equals("LTORG") || line.opcode.equals("END")) {
                for (String lit : pendingLiterals) {
                    loc += getLiteralSize(lit);
                }
                pendingLiterals.clear();
            } else {
                loc += getSize(line);
            }
        }
        return addrs;
    }

    private int findSymbolAddr(List<SourceLine> lines, List<Integer> addrs, String name) {
        for (int i = 0; i < lines.size(); i++) {
            SourceLine line = lines.get(i);
            if (!line.skip && name.equals(line.label) && !line.opcode.equals("START")) {
                return addrs.get(i);
            }
        }
        return -1;
    }

    private int findIndexByLineNum(List<SourceLine> lines, int lineNum) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).lineNum == lineNum) return i;
        }
        return -1;
    }

    private boolean isFormat3(SourceLine line) {
        if (line.skip || line.opcode.isEmpty()) return false;
        String op = line.opcode;
        if (op.startsWith("+") || op.startsWith("&")) return false;
        if (FMT1.contains(op) || FMT2.contains(op) || FMT5.contains(op)) return false;
        return !Arrays.asList("START", "END", "LTORG", "RESW", "RESB", "WORD", "BYTE").contains(op);
    }

    private String cleanOperand(String op) {
        if (op == null || op.isEmpty() || op.trim().startsWith("=")) return "";
        String s = op.trim();
        if (s.startsWith("#") || s.startsWith("@")) s = s.substring(1).trim();
        int comma = s.indexOf(',');
        if (comma != -1) s = s.substring(0, comma).trim();
        if (s.matches("[+-]?\\d+")) return "";
        return s;
    }

    private int getSize(SourceLine line) {
        String op = line.opcode;
        if (op.startsWith("+")) return 4;
        if (op.startsWith("&")) return 3;
        if (FMT1.contains(op)) return 1;
        if (FMT2.contains(op)) return 2;
        if (FMT5.contains(op)) return 3;
        if (op.equals("WORD")) return 3;
        if (op.equals("RESW")) return 3 * parseDec(line.operand);
        if (op.equals("RESB")) return parseDec(line.operand);
        if (op.equals("BYTE")) return getLiteralSize("=" + line.operand);
        return 3;
    }

    private int getLiteralSize(String lit) {
        String s = lit.trim();
        if (s.startsWith("=")) s = s.substring(1).trim();
        if (s.length() >= 3 && s.charAt(1) == '\'' && s.endsWith("'")) {
            char type = Character.toUpperCase(s.charAt(0));
            String body = s.substring(2, s.length() - 1);
            if (type == 'C') return body.length();
            if (type == 'X') return (body.length() + 1) / 2;
        }
        return 0;
    }

    private int parseHex(String s) {
        try { return Integer.parseInt(s.trim(), 16); } catch (Exception e) { return 0; }
    }

    private int parseDec(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }
}