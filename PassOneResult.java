import java.util.ArrayList;
import java.util.List;

    public class PassOneResult {

        private List<IntermediateLine> intermediateLines;
        private SymbolTable symbolTable;
        private LiteralTable literalTable;

        private int startAddress;
        private int programLength;
        private String programName;
        private String endOperand;

        public PassOneResult() {
            intermediateLines = new ArrayList<>();
            symbolTable = new SymbolTable();
            literalTable = new LiteralTable();
        }

        public List<IntermediateLine> getIntermediateLines() {
            return intermediateLines;
        }

        public SymbolTable getSymbolTable() {
            return symbolTable;
        }

        public LiteralTable getLiteralTable() {
            return literalTable;
        }

        public int getStartAddress() {
            return startAddress;
        }

        public void setStartAddress(int startAddress) {
            this.startAddress = startAddress;
        }

        public int getProgramLength() {
            return programLength;
        }

        public void setProgramLength(int programLength) {
            this.programLength = programLength;
        }

        public String getProgramName() {
            return programName;
        }

        public void setProgramName(String programName) {
            this.programName = programName;
        }

        public String getEndOperand() {
            return endOperand;
        }

        public void setEndOperand(String endOperand) {
            this.endOperand = endOperand;
        }

        public void addIntermediateLine(IntermediateLine line) {
            intermediateLines.add(line);
        }
    }

