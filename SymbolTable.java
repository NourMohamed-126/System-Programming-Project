import java.util.HashMap;
import java.util.List;

public class SymbolTable {
// hashmap key=string(symbol), value=symbolEntry(data)
    private HashMap<String, SymbolEntry> table;

    public SymbolTable() {
        table = new HashMap<>();
    }

    public void addForwardReference(String name, int address, int lineNumber, SourceLine sourceline ) {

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
        //isdefined() el tanya de el fe el Symbol entry
    }
}