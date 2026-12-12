import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;


public class SourceLine {
    public int lineNum;
    public String raw;
    public boolean skip;
    public String label;
    public String opcode;
    public String operand;
    //example LOOP LDA VALUE
    // label= LOOP , opcode = LDA , operand= VALUE

    public SourceLine(int lineNum, String raw, boolean skip, String label, String opcode, String operand) {
        this.lineNum = lineNum;
        this.raw = raw;
        this.skip = skip;
        this.label = label;
        this.opcode = opcode;
        this.operand = operand;
    }

    public boolean hasLabel() {
        return label != null && !label.isEmpty();
    }
}

