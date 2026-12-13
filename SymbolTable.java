
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SymbolTable {

    private Map<String, SymbolEntry> table;

    public SymbolTable() {
        table = new LinkedHashMap<>();
    }

    public void addForwardReference(
            String name,
            int address,
            int lineNumber,
            SourceLine sourceline) {

        SymbolEntry symbol = table.get(name);

        if (symbol == null) {
            symbol = new SymbolEntry(name);
            table.put(name, symbol);
        }

        if (!symbol.isDefined()) {
            ForwardReference reference =
                    new ForwardReference(address, sourceline);

            symbol.addForwardReference(reference);
        }
    }

    public List<ForwardReference> defineSymbol(String name, int address) {

        SymbolEntry symbol = table.get(name);

        if (symbol == null) {
            symbol = new SymbolEntry(name);
            table.put(name, symbol);
        }

        if (symbol.isDefined()) {
            throw new IllegalArgumentException("Duplicate symbol: " + name);
        }

        symbol.define(address);

        return symbol.takeForwardReference();
    }

    public SymbolEntry getSymbol(String name) {
        return table.get(name);
    }

    public boolean isDefined(String name) {
        SymbolEntry symbol = table.get(name);
        return symbol != null && symbol.isDefined();
    }
}
