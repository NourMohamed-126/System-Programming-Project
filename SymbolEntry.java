import java.util.ArrayList;
import java.util.List;

public class SymbolEntry {

        private String name;
        private int address;
        private boolean defined;
        private List<ForwardReference> forwardReferences;

    public SymbolEntry(String name) {
        this.name = name;
        this.address = -1;
        this.defined = false;
        this.forwardReferences = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getAddress() {
        return address;
    }

    public void setAddress(int address) {
        this.address = address;
    }

    public boolean isDefined() {
        return defined;
    }

    public void setDefined(boolean defined) {
        this.defined = defined;
    }

    public List<ForwardReference> getForwardReferences() {
        return forwardReferences;
    }

    public void setForwardRefrences(List<ForwardReference> forwardRefrences) {
        this.forwardReferences = forwardRefrences;
    }
    public void define(int address){
        this.address=address;
        this.defined=true;
    }
    public void addForwardReference(ForwardReference reference){
        forwardReferences.add(reference);
    }
    public List<ForwardReference> takeForwardReference(){
        List<ForwardReference> references = new ArrayList<>(forwardReferences);
        forwardReferences.clear();
        return references;
    }
}


