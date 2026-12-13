
import java.util.HashMap;
import java.util.Map;

public class OpcodeTable {

    private static final Map<String, Integer> OPCODES = new HashMap<>();
    private static final Map<String, Integer> FORMATS = new HashMap<>();

    static {
        // Format 1
        add("FIX", 0xC4, 1);
        add("FLOAT", 0xC0, 1);
        add("HIO", 0xF4, 1);
        add("NORM", 0xC8, 1);
        add("SIO", 0xF0, 1);
        add("TIO", 0xF8, 1);

        // Format 2
        add("ADDR", 0x90, 2);
        add("CLEAR", 0xB4, 2);
        add("COMPR", 0xA0, 2);
        add("DIVR", 0x9C, 2);
        add("MULR", 0x98, 2);
        add("RMO", 0xAC, 2);
        add("SHIFTL", 0xA4, 2);
        add("SHIFTR", 0xA8, 2);
        add("SUBR", 0x94, 2);
        add("SVC", 0xB0, 2);
        add("TIXR", 0xB8, 2);

        // Format 3 / 4
        add("ADD", 0x18, 3);
        add("ADDF", 0x58, 3);
        add("AND", 0x40, 3);
        add("COMP", 0x28, 3);
        add("COMPF", 0x88, 3);
        add("DIV", 0x24, 3);
        add("DIVF", 0x64, 3);
        add("J", 0x3C, 3);
        add("JEQ", 0x30, 3);
        add("JGT", 0x34, 3);
        add("JLT", 0x38, 3);
        add("JSUB", 0x48, 3);
        add("LDA", 0x00, 3);
        add("LDB", 0x68, 3);
        add("LDCH", 0x50, 3);
        add("LDF", 0x70, 3);
        add("LDL", 0x08, 3);
        add("LDS", 0x6C, 3);
        add("LDT", 0x74, 3);
        add("LDX", 0x04, 3);
        add("LPS", 0xD0, 3);
        add("MUL", 0x20, 3);
        add("MULF", 0x60, 3);
        add("OR", 0x44, 3);
        add("RD", 0xD8, 3);
        add("RSUB", 0x4C, 3);
        add("SSK", 0xEC, 3);
        add("STA", 0x0C, 3);
        add("STB", 0x78, 3);
        add("STCH", 0x54, 3);
        add("STF", 0x80, 3);
        add("STI", 0xD4, 3);
        add("STL", 0x14, 3);
        add("STS", 0x7C, 3);
        add("STSW", 0xE8, 3);
        add("STT", 0x84, 3);
        add("STX", 0x10, 3);
        add("SUB", 0x1C, 3);
        add("SUBF", 0x5C, 3);
        add("TD", 0xE0, 3);
        add("TIX", 0x2C, 3);
        add("WD", 0xDC, 3);

        // Modified SIC/XE instructions
        add("ADDK", 0xB9, 5);
        add("SUBK", 0xB5, 5);
    }

    private static void add(String name, int opcode, int format) {
        OPCODES.put(name, opcode);
        FORMATS.put(name, format);
    }

    public static Integer getOpcode(String mnemonic) {
        if (mnemonic == null) return null;
        return OPCODES.get(mnemonic.toUpperCase());
    }

    public static Integer getFormat(String mnemonic) {
        if (mnemonic == null) return null;
        return FORMATS.get(mnemonic.toUpperCase());
    }

    public static boolean contains(String mnemonic) {
        return getOpcode(mnemonic) != null;
    }
}
