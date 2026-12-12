import java.util.ArrayList;
import java.util.List;

    public class LiteralEntry {

        private String text;
        private int length;
        private int address;
        private boolean placed;
        private List<LiteralReference> literalReferences;
        //example LDA =C'EOF'
        //text= C'EOF', length(byte)=3 bytes, address= b3d ma ythat fe literal pool, placed= ethat fe el literal pool wla la
        // list = kol el instructions elii use el literal abel ma ythat fe el pool

        public LiteralEntry(String text, int length) {
            this.text = text;
            this.length = length;
            this.address = -1; // meaning that literal registed in literal tabel bs lesa mt3rftsh fe el program (pool)
            this.placed = false;
            this.literalReferences = new ArrayList<>();
        }

        public String getText() {
            return text;
        }

        public int getLength() {
            return length;
        }

        public int getAddress() {
            return address;
        }

        public boolean isPlaced() {
            return placed;
        }

        public List<LiteralReference> getLiteralReferences() {
            return literalReferences;
        }

        public void addLiteralReference (LiteralReference reference) {
            literalReferences.add(reference);
        }
        // btsagel en el literal ethat fe literal pool
        // example LiteralEntry entry = new LiteralEntry("=C'EOF', 3)
        //entry.place(2050)
        //entry.isplaced()-> true
        public void place(int address) {
            this.address = address;
            this.placed = true;
        }

        public List<LiteralReference> takeLiteralReferences() {
            List<LiteralReference> references = new ArrayList<>(literalReferences);
            literalReferences.clear();

            return references;
        }
    }

