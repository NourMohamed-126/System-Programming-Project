
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PassOneResult {

    private List<IntermediateLine> intermediateLines;
    private SymbolTable symbolTable;
    private LiteralTable literalTable;

    private int startAddress;
    private int programLength;

    private String programName;
    private String endOperand;

    // Resolved forward references, grouped by symbol name
    private Map<String, List<ForwardReference>> resolvedSymbolReferences;

    // Resolved literal references, grouped by literal text
    private Map<String, List<LiteralReference>> resolvedLiteralReferences;

    // General errors
    private List<String> errors;

    public PassOneResult() {

        intermediateLines = new ArrayList<>();

        symbolTable = new SymbolTable();
        literalTable = new LiteralTable();

        resolvedSymbolReferences = new LinkedHashMap<>();
        resolvedLiteralReferences = new LinkedHashMap<>();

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
    }

    public Map<String, List<LiteralReference>>
    getResolvedLiteralReferences() {

        return resolvedLiteralReferences;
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
