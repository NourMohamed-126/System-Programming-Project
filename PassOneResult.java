import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PassOneResult {

    public static class CorrectionEvent {
        public static final String SYMBOL = "SYMBOL";
        public static final String LITERAL = "LITERAL";

        private final String type;
        private final String name;
        private final List<ForwardReference> symbolReferences;
        private final List<LiteralReference> literalReferences;

        public CorrectionEvent(
                String type,
                String name,
                List<ForwardReference> symbolReferences,
                List<LiteralReference> literalReferences) {

            this.type = type;
            this.name = name;

            this.symbolReferences = symbolReferences == null
                    ? new ArrayList<>()
                    : new ArrayList<>(symbolReferences);

            this.literalReferences = literalReferences == null
                    ? new ArrayList<>()
                    : new ArrayList<>(literalReferences);
        }

        public String getType() {
            return type;
        }

        public String getName() {
            return name;
        }

        public List<ForwardReference> getSymbolReferences() {
            return symbolReferences;
        }

        public List<LiteralReference> getLiteralReferences() {
            return literalReferences;
        }
    }

    private List<IntermediateLine> intermediateLines;
    private SymbolTable symbolTable;
    private LiteralTable literalTable;

    private int startAddress;
    private int programLength;

    private String programName;
    private String endOperand;

    private Map<String, List<ForwardReference>> resolvedSymbolReferences;
    private Map<String, List<LiteralReference>> resolvedLiteralReferences;

    private List<CorrectionEvent> correctionEvents;
    private List<String> errors;

    public PassOneResult() {
        intermediateLines = new ArrayList<>();
        symbolTable = new SymbolTable();
        literalTable = new LiteralTable();

        resolvedSymbolReferences = new LinkedHashMap<>();
        resolvedLiteralReferences = new LinkedHashMap<>();

        correctionEvents = new ArrayList<>();
        errors = new ArrayList<>();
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

    public void addResolvedSymbolReferences(
            String symbol,
            List<ForwardReference> references) {

        if (references == null || references.isEmpty()) {
            return;
        }

        resolvedSymbolReferences
                .computeIfAbsent(symbol, k -> new ArrayList<>())
                .addAll(references);

        correctionEvents.add(new CorrectionEvent(
                CorrectionEvent.SYMBOL,
                symbol,
                references,
                null
        ));
    }

    public Map<String, List<ForwardReference>>
    getResolvedSymbolReferences() {
        return resolvedSymbolReferences;
    }

    public void addResolvedLiteralReferences(
            String literal,
            List<LiteralReference> references) {

        if (references == null || references.isEmpty()) {
            return;
        }

        resolvedLiteralReferences
                .computeIfAbsent(literal, k -> new ArrayList<>())
                .addAll(references);

        correctionEvents.add(new CorrectionEvent(
                CorrectionEvent.LITERAL,
                literal,
                null,
                references
        ));
    }

    public Map<String, List<LiteralReference>>
    getResolvedLiteralReferences() {
        return resolvedLiteralReferences;
    }

    public List<CorrectionEvent> getCorrectionEvents() {
        return correctionEvents;
    }

    public void addError(String error) {
        if (error != null && !error.isEmpty()) {
            errors.add(error);
        }
    }

    public List<String> getErrors() {
        return errors;
    }
}