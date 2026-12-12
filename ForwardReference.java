public class ForwardReference {
// instruction use symbol before it define
        private int address;
        private int lineNumber;
        private SourceLine sourceline;

        public ForwardReference(int address, SourceLine sourceline) {
            this.address = address;
            this.sourceline = sourceline;
            this.lineNumber = sourceline.lineNum;
        }

        public int getAddress() {
            return address;
        }

        public void setAddress(int address) {
            this.address = address;
        }

        public int getLineNumber() {
            return lineNumber;
        }

        public void setLineNumber(int lineNumber) {
            this.lineNumber = lineNumber;
        }

        public SourceLine getSourceline() {
        return sourceline;
    }

        public void setSourceline(SourceLine sourceline) {
        this.sourceline = sourceline;
    }
}


