import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AssemblyReader {

    public static final List<String> MNEMONICS = Arrays.asList(
            "START", "END", "LTORG", "RESW", "RESB", "WORD", "BYTE",
            "FIX", "FLOAT", "NORM",
            "ADDR", "CLEAR", "COMPR", "DIVR", "MULR", "RMO", "SHIFTL", "SHIFTR", "SUBR", "SVC", "TIXR",
            "ADD", "ADDF", "AND", "COMP", "COMPF", "DIV", "DIVF", "J", "JEQ", "JGT", "JLT",
            "JSUB", "LDA", "LDB", "LDCH", "LDF", "LDL", "LDS", "LDT", "LDX", "LPS",
            "MUL", "MULF", "OR", "RD", "RSUB", "SSK", "STA", "STB", "STCH", "STF",
            "STI", "STL", "STS", "STSW", "STT", "STX", "SUB", "SUBF", "TD", "TIX", "WD",
            "ADDK", "SUBK"
    );


    public List<SourceLine> read(String filePath) throws IOException {
        List<String> rawLines = Files.readAllLines(Path.of(filePath));
        List<SourceLine> lines = new ArrayList<>();

        for (int i = 0; i < rawLines.size(); i++) {
            String raw = rawLines.get(i);
            String trimmed = raw.trim();

            if (trimmed.isEmpty() || trimmed.startsWith(".")) {
                lines.add(new SourceLine(i + 1, raw, true, "", "", ""));
                continue;
            }

            String code = removeInlineComment(trimmed).trim();
            String[] parts = code.split("\\s+");

            String label = "";
            String opcode = "";
            String operand = "";

            if (parts.length == 1) {
                if (isMnemonic(parts[0])) {
                    opcode = parts[0].toUpperCase();
                } else {
                    label = parts[0];
                }
            } else if (parts.length == 2) {
                if (isMnemonic(parts[0])) {
                    opcode = parts[0].toUpperCase();
                    operand = parts[1];
                } else {
                    label = parts[0];
                    opcode = parts[1].toUpperCase();
                }
            } else if (parts.length >= 3) {
                if (isMnemonic(parts[0])) {
                    opcode = parts[0].toUpperCase();
                    operand = joinFrom(parts, 1);
                } else {
                    label = parts[0];
                    opcode = parts[1].toUpperCase();
                    operand = joinFrom(parts, 2);
                }
            }

            lines.add(new SourceLine(i + 1, raw, false, label, opcode, operand));
        }

        return lines;
    }

    private boolean isMnemonic(String word) {
        String clean = word.toUpperCase();
        if (clean.startsWith("+") || clean.startsWith("&")) {
            clean = clean.substring(1);
        }
        return MNEMONICS.contains(clean);
    }

    private String removeInlineComment(String s) {
        boolean inQuote = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'') inQuote = !inQuote;
            if (c == '.' && !inQuote) return s.substring(0, i);
        }
        return s;
    }

    private String joinFrom(String[] parts, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < parts.length; i++) {
            if (i > start) sb.append(" ");
            sb.append(parts[i]);
        }
        return sb.toString();
    }
}
