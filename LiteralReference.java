public class LiteralReference {
// da store el instruction eli used el literal 3ashan y3mel correction b3den
        private int address;
        private int lineNumber;
        private SourceLine sourceLine;

        public LiteralReference(int address, SourceLine sourceLine) {
            this.address = address;
            this.sourceLine = sourceLine;
            this.lineNumber = sourceLine.lineNum;
        }

        public int getAddress() {
            return address;
        }

        public int getLineNumber() {
            return lineNumber;
        }

        public SourceLine getSourceLine() {
            return sourceLine;
        }
    }

