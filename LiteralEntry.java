import java.util.ArrayList;
import java.util.List;

    public class LiteralEntry {

        private String text;
        private int length;
        private int address;
        private boolean placed;
        private List<LiteralReference> forwardReferences;

        public LiteralEntry(String text, int length) {
            this.text = text;
            this.length = length;
            this.address = -1;
            this.placed = false;
            this.forwardReferences = new ArrayList<>();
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

        public List<LiteralReference> getForwardReferences() {
            return forwardReferences;
        }

        public void addForwardReference(LiteralReference reference) {
            forwardReferences.add(reference);
        }

        public void place(int address) {
            this.address = address;
            this.placed = true;
        }

        public List<LiteralReference> takeForwardReferences() {
            List<LiteralReference> references =
                    new ArrayList<>(forwardReferences);

            forwardReferences.clear();

            return references;
        }
    }

