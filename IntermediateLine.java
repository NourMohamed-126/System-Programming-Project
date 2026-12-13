
import java.util.ArrayList;
import java.util.List;

public class IntermediateLine {

    private SourceLine sourceLine;
    private int address;
    private int size;
    private List<String> errors;

    public IntermediateLine(SourceLine sourceLine, int address, int size, String error) {
        this.sourceLine = sourceLine;
        this.address = address;
        this.size = size;
        this.errors = new ArrayList<>();

        if (error != null && !error.isEmpty()) {
            this.errors.add(error);
        }
    }

    public SourceLine getSourceLine() {
        return sourceLine;
    }

    public int getAddress() {
        return address;
    }

    public int getSize() {
        return size;
    }

    public List<String> getErrors() {
        return errors;
    }

    public void addError(String error) {
        if (error != null && !error.isEmpty()) {
            errors.add(error);
        }
    }
}
