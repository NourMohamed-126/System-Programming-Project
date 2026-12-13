public final class ObjItem {

    public enum Kind { DATA, CORRECTION, FLUSH }

    private final Kind kind;
    private final int address;
    private final String code;
    private final int mask;

    private ObjItem(Kind kind, int address, String code, int mask) {
        this.kind = kind;
        this.address = address;
        this.code = code;
        this.mask = mask;
    }

    public static ObjItem data(int address, String code, int mask) {
        return new ObjItem(Kind.DATA, address, code, mask);
    }

    public static ObjItem correction(int address, String code, int mask) {
        return new ObjItem(Kind.CORRECTION, address, code, mask);
    }

    public static ObjItem flush() {
        return new ObjItem(Kind.FLUSH, -1, "", 0);
    }

    public Kind getKind() {
        return kind;
    }

    public int getAddress() {
        return address;
    }

    public String getCode() {
        return code;
    }

    public int getMask() {
        return mask;
    }

    @Override
    public String toString() {
        return kind + " " + (address < 0 ? "" : String.format("%06X ", address))
                + code + (mask != 0 ? String.format(" mask=%03X", mask) : "");
    }
}