public class ForwardReference {
// instruction use symbol before it define
        private int address;
        private int lineNumber;

        public ForwardReference(int address, int lineNumber) {
            this.address = address;
            this.lineNumber = lineNumber;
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
    }


