
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LiteralTable {

    private Map<String, LiteralEntry> table;

    public LiteralTable() {
        table = new LinkedHashMap<>();
    }

    private int calculateLength(String literal) {

        if (literal == null || literal.length() < 4
                || literal.charAt(0) != '='
                || literal.charAt(2) != '\''
                || literal.charAt(literal.length() - 1) != '\'') {

            throw new IllegalArgumentException("Invalid literal: " + literal);
        }

        char type = Character.toUpperCase(literal.charAt(1));

        if (type != 'C' && type != 'X') {
            throw new IllegalArgumentException("Unknown literal type: " + literal);
        }

        String value = literal.substring(3, literal.length() - 1);

        if (type == 'C') {
            return value.length();
        }

        if (value.isEmpty() || value.length() % 2 != 0) {
            throw new IllegalArgumentException(
                    "Hex literal must contain a non-empty even number of digits: "
                            + literal);
        }

        if (!value.matches("[0-9A-Fa-f]+")) {
            throw new IllegalArgumentException(
                    "Invalid hexadecimal literal: " + literal);
        }

        return value.length() / 2;
    }

    public LiteralEntry addReference(
            String literal, int address, SourceLine sourceLine) {

        LiteralEntry entry = table.get(literal);

        if (entry == null) {
            int length = calculateLength(literal);
            entry = new LiteralEntry(literal, length);
            table.put(literal, entry);
        }

        if (!entry.isPlaced()) {
            LiteralReference reference =
                    new LiteralReference(address, sourceLine);

            entry.addLiteralReference(reference);
        }

        return entry;
    }

    public List<LiteralEntry> getUnplacedLiterals() {

        List<LiteralEntry> result = new ArrayList<>();

        for (LiteralEntry entry : table.values()) {
            if (!entry.isPlaced()) {
                result.add(entry);
            }
        }

        return result;
    }

    public List<LiteralReference> placeLiteral(String literal, int address) {

        LiteralEntry entry = table.get(literal);

        if (entry == null) {
            throw new IllegalArgumentException("Literal not found: " + literal);
        }

        if (entry.isPlaced()) {
            throw new IllegalArgumentException("Literal already placed: " + literal);
        }

        entry.place(address);

        return entry.takeLiteralReferences();
    }

    public LiteralEntry getLiteral(String literal) {
        return table.get(literal);
    }

    public boolean isPlaced(String literal) {
        LiteralEntry entry = table.get(literal);
        return entry != null && entry.isPlaced();
    }

    public List<LiteralEntry> getAllLiterals() {
        return new ArrayList<>(table.values());
    }
}
