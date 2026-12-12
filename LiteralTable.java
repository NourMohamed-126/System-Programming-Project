import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

    public class LiteralTable {

        private Map<String, LiteralEntry> table;

        public LiteralTable() {
            table = new LinkedHashMap<>();
        }

        // Calculate the literal size in bytes
        private int calculateLength(String literal) {

            if (literal == null || literal.length() < 4
                    || literal.charAt(0) != '=') {
                throw new IllegalArgumentException(
                        "Invalid literal: " + literal);
            }

            char type = literal.charAt(1);

            if (literal.charAt(2) != '\''
                    || literal.charAt(literal.length() - 1) != '\'') {
                throw new IllegalArgumentException(
                        "Invalid literal: " + literal);
            }

            String value = literal.substring(3, literal.length() - 1);

            if (type == 'C') {
                return value.length();
            }

            if (type == 'X') {
                if (value.length() % 2 != 0) {
                    throw new IllegalArgumentException(
                            "Odd number of hex digits: " + literal);
                }

                if (!value.matches("[0-9A-Fa-f]*")) {
                    throw new IllegalArgumentException(
                            "Invalid hexadecimal literal: " + literal);
                }

                return value.length() / 2;
            }

            throw new IllegalArgumentException(
                    "Unknown literal type: " + literal);
        }

        // Add a literal reference
        public LiteralEntry addReference(
                String literal,
                int address,
                SourceLine sourceLine) {

            LiteralEntry entry = table.get(literal);

            if (entry == null) {
                int length = calculateLength(literal);

                entry = new LiteralEntry(literal, length);
                table.put(literal, entry);
            }

            if (!entry.isPlaced()) {
                LiteralReference reference =
                        new LiteralReference(address, sourceLine);

                entry.addForwardReference(reference);
            }

            return entry;
        }

        // Get all literals that have not been placed yet
        public List<LiteralEntry> getUnplacedLiterals() {

            List<LiteralEntry> result = new ArrayList<>();

            for (LiteralEntry entry : table.values()) {
                if (!entry.isPlaced()) {
                    result.add(entry);
                }
            }

            return result;
        }

        // Place a literal in the pool
        public List<LiteralReference> placeLiteral(
                String literal,
                int address) {

            LiteralEntry entry = table.get(literal);

            if (entry == null) {
                throw new IllegalArgumentException(
                        "Literal not found: " + literal);
            }

            if (entry.isPlaced()) {
                throw new IllegalArgumentException(
                        "Literal already placed: " + literal);
            }

            entry.place(address);

            return entry.takeForwardReferences();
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

