import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Swing GUI for the one-pass SIC/XE assembler, with a Dark / Light theme.
 * Put this file next to the other .java files and run it.
 * No existing class is modified.
 */
public class AssemblerGUI extends JFrame {

    public AssemblerGUI() {
        super("SIC/XE One-Pass Assembler");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setContentPane(new Content());
        setSize(1200, 740);
        setMinimumSize(new Dimension(900, 560));
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (Exception ignored) { }
        SwingUtilities.invokeLater(() -> new AssemblerGUI().setVisible(true));
    }

    // ==================================================================
    // Theme
    // ==================================================================

    static final class Theme {
        boolean dark;
        // surfaces
        Color bg, panel, toolbar, editorBg, gutter, border, stripe, errorBg;
        // text
        Color text, muted, selection, selectionText;
        // status / accents
        Color ok, err, warn, accent, accentHover, btn, btnHover, thumb, thumbHover;
        // syntax
        Color label, instruction, directive, comment, literal, number, punct;

        static Color c(int rgb) { return new Color(rgb); }

        static Theme dark() {
            Theme t = new Theme();
            t.dark = true;
            t.bg = c(0x1E1E1E);       t.panel = c(0x252526);   t.toolbar = c(0x2D2D30);
            t.editorBg = c(0x1E1E1E); t.gutter = c(0x252526);  t.border = c(0x3E3E42);
            t.stripe = c(0x232324);   t.errorBg = c(0x3A1D1D);
            t.text = c(0xD4D4D4);     t.muted = c(0x8B8B8B);
            t.selection = c(0x264F78); t.selectionText = c(0xFFFFFF);
            t.ok = c(0x89D185);       t.err = c(0xF48771);     t.warn = c(0xE5A04B);
            t.accent = c(0x0E639C);   t.accentHover = c(0x1177BB);
            t.btn = c(0x3C3C3C);      t.btnHover = c(0x4A4A4D);
            t.thumb = c(0x424242);    t.thumbHover = c(0x5A5A5A);
            t.label = c(0x4FC1FF);    t.instruction = c(0xC586C0); t.directive = c(0xDCDCAA);
            t.comment = c(0x6A9955);  t.literal = c(0xCE9178);     t.number = c(0xB5CEA8);
            t.punct = c(0xD7BA7D);
            return t;
        }

        static Theme light() {
            Theme t = new Theme();
            t.dark = false;
            t.bg = c(0xFFFFFF);       t.panel = c(0xF3F3F3);   t.toolbar = c(0xEDEDEE);
            t.editorBg = c(0xFFFFFF); t.gutter = c(0xF7F7F7);  t.border = c(0xD4D4D4);
            t.stripe = c(0xF6F8FA);   t.errorBg = c(0xFFEBE9);
            t.text = c(0x1F2328);     t.muted = c(0x6E7781);
            t.selection = c(0xB6D7FF); t.selectionText = c(0x000000);
            t.ok = c(0x1A7F37);       t.err = c(0xCF222E);     t.warn = c(0x9A6700);
            t.accent = c(0x0969DA);   t.accentHover = c(0x0860CA);
            t.btn = c(0xE6E8EB);      t.btnHover = c(0xD8DCE0);
            t.thumb = c(0xC1C1C1);    t.thumbHover = c(0x9E9E9E);
            t.label = c(0x0550AE);    t.instruction = c(0x8250DF); t.directive = c(0xBC4C00);
            t.comment = c(0x6E7781);  t.literal = c(0x116329);     t.number = c(0xB35900);
            t.punct = c(0x953800);
            return t;
        }
    }

    private static Theme theme = Theme.dark();

    private static final Font UI_FONT = pickFont(Font.PLAIN, 12,
            "Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter", "Dialog");
    private static final Font MONO = pickFont(Font.PLAIN, 13,
            "Cascadia Mono", "Consolas", "JetBrains Mono", "Menlo", "DejaVu Sans Mono", "Monospaced");

    private static Font pickFont(int style, int size, String... names) {
        Set<String> available = new HashSet<>(java.util.Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String n : names) {
            if (available.contains(n) || n.equals("Dialog") || n.equals("Monospaced")) {
                return new Font(n, style, size);
            }
        }
        return new Font(Font.SANS_SERIF, style, size);
    }

    // ==================================================================
    // Main content panel (everything lives here so it can also be
    // created without a window)
    // ==================================================================

    static class Content extends JPanel {

        private static final String SAMPLE =
                "COPY    START   1000\n"
              + "FIRST   LDA     ALPHA\n"
              + "        ADD     BETA\n"
              + "        STA     GAMMA\n"
              + "        LDA     =C'EOF'\n"
              + "        LDB     =X'05'\n"
              + "        J       FIRST\n"
              + "ALPHA   WORD    5\n"
              + "BETA    WORD    7\n"
              + "GAMMA   RESW    1\n"
              + "        END     FIRST\n";

        private final JTextPane sourcePane = new NoWrapPane();
        private final JTextPane objectPane = readOnlyPane();
        private final JTextPane rearrangedPane = readOnlyPane();
        private final JTextPane tracePane = readOnlyPane();

        private final DefaultTableModel intermediateModel = model(
                "Line", "Address", "Size", "Label", "Opcode", "Operand", "Errors");
        private final DefaultTableModel symbolModel = model("Symbol", "Address");
        private final DefaultTableModel literalModel = model("Literal", "Length", "Address");
        private final DefaultTableModel correctionModel = model("Type", "Name", "Addresses to correct");

        private final JLabel status = new JLabel("Ready.");
        private boolean statusError = false;
        private final JTabbedPane tabs = new JTabbedPane();
        private final FlatButton themeBtn = new FlatButton("Light theme", false);

        private String baseName = "program";
        private List<String> lastObject;
        private String lastRearranged = "";
        private String lastTrace = "";
        private String traceDisplay = "";

        Content() {
            super(new BorderLayout());

            // ---------- toolbar ----------
            JPanel toolbar = new JPanel(new BorderLayout());
            toolbar.putClientProperty("role", "toolbar");

            JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            leftBtns.setOpaque(false);
            leftBtns.add(new FlatButton("Open...", false, e -> openFile()));
            leftBtns.add(new FlatButton("Save source...", false, e -> saveSource()));
            leftBtns.add(separator());
            leftBtns.add(new FlatButton("Assemble  \u25B6", true, e -> assemble()));
            leftBtns.add(separator());
            leftBtns.add(new FlatButton("Save outputs...", false, e -> saveOutputs()));
            leftBtns.add(new FlatButton("Sample", false, e -> {
                sourcePane.setText(SAMPLE);
                baseName = "program";
            }));
            leftBtns.add(new FlatButton("Clear", false, e -> sourcePane.setText("")));
            toolbar.add(leftBtns, BorderLayout.WEST);

            JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            rightBtns.setOpaque(false);
            themeBtn.addActionListener(e -> {
                theme = theme.dark ? Theme.light() : Theme.dark();
                applyTheme();
            });
            rightBtns.add(themeBtn);
            toolbar.add(rightBtns, BorderLayout.EAST);
            add(toolbar, BorderLayout.NORTH);

            // ---------- source editor with line numbers ----------
            sourcePane.setFont(MONO);
            sourcePane.setText(SAMPLE);
            sourcePane.getDocument().addDocumentListener(new DocumentListener() {
                private void refresh() {
                    SwingUtilities.invokeLater(
                            () -> SyntaxHighlighter.highlight(sourcePane.getStyledDocument()));
                }
                @Override public void insertUpdate(DocumentEvent e) { refresh(); }
                @Override public void removeUpdate(DocumentEvent e) { refresh(); }
                @Override public void changedUpdate(DocumentEvent e) { }
            });
            JScrollPane sourceScroll = scroll(sourcePane, false);
            sourceScroll.setRowHeaderView(new LineNumbers(sourcePane));

            JPanel left = new JPanel(new BorderLayout());
            left.add(header("ASSEMBLY SOURCE"), BorderLayout.NORTH);
            left.add(sourceScroll, BorderLayout.CENTER);

            // ---------- result tabs ----------
            tabs.setUI(new FlatTabsUI());
            tabs.setOpaque(true);
            tabs.setBorder(null);
            tabs.setFont(UI_FONT);
            tabs.addTab("Object Program", scroll(objectPane, false));
            tabs.addTab("Rearranged", scroll(rearrangedPane, false));
            tabs.addTab("Intermediate", scroll(table(intermediateModel, 6, 1, 3, 4,
                    50, 80, 50, 100, 80, 150, 300), true));
            tabs.addTab("Symbols", scroll(table(symbolModel, -1, 1, 0, -1, 160, 100), true));
            tabs.addTab("Literals", scroll(table(literalModel, -1, 2, 0, -1, 160, 80, 120), true));
            tabs.addTab("Corrections", scroll(table(correctionModel, -1, 2, 1, 0,
                    90, 140, 400), true));
            tabs.addTab("Trace / Errors", scroll(tracePane, false));

            JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, tabs);
            split.setUI(new BasicSplitPaneUI() {
                @Override
                public BasicSplitPaneDivider createDefaultDivider() {
                    return new BasicSplitPaneDivider(this) {
                        @Override public void paint(Graphics g) {
                            g.setColor(theme.border);
                            g.fillRect(0, 0, getWidth(), getHeight());
                        }
                        @Override public void setBorder(Border b) { }
                    };
                }
            });
            split.setBorder(null);
            split.setDividerSize(4);
            split.setDividerLocation(430);
            split.setResizeWeight(0.35);
            add(split, BorderLayout.CENTER);

            // ---------- status bar ----------
            JPanel bar = new JPanel(new BorderLayout());
            bar.putClientProperty("role", "status");
            status.setFont(UI_FONT);
            bar.add(status, BorderLayout.WEST);
            JLabel hint = new JLabel("Ctrl+Enter = Assemble");
            hint.setFont(UI_FONT);
            hint.putClientProperty("role", "muted");
            bar.add(hint, BorderLayout.EAST);
            add(bar, BorderLayout.SOUTH);

            // Ctrl+Enter
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("control ENTER"), "assemble");
            getActionMap().put("assemble", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { assemble(); }
            });

            setStatus("Ready.", false);
            applyTheme();
        }

        // --------------------------------------------------------------
        // Assemble (same pipeline as Main.java)
        // --------------------------------------------------------------

        void assemble() {
            clearResults();
            Path temp = null;
            try {
                temp = Files.createTempFile("sicxe_", ".asm");
                Files.writeString(temp, sourcePane.getText(), StandardCharsets.UTF_8);

                AssemblyReader reader = new AssemblyReader();
                Rearrangement rearrangement = new Rearrangement();
                PassOne passOne = new PassOne(reader, rearrangement);
                PassOneResult result = passOne.run(temp.toString());

                ObjectProgramGenerator generator = new ObjectProgramGenerator(result);
                List<String> objectProgram = generator.generate();

                lastObject = objectProgram;
                showObjectProgram(objectProgram);

                StringBuilder re = new StringBuilder();
                for (SourceLine l : rearrangement.rearrangedLines) {
                    re.append(l.raw).append("\n");
                }
                lastRearranged = re.toString();
                rearrangedPane.setText(lastRearranged);
                SyntaxHighlighter.highlight(rearrangedPane.getStyledDocument());

                fillIntermediate(result);
                fillLiterals(result);
                fillCorrections(result);

                StringBuilder trace = new StringBuilder(rearrangement.getTraceReport());
                trace.append("\n--- PASS ONE ERRORS ---\n");
                for (String er : result.getErrors()) trace.append(er).append("\n");
                trace.append("\n--- OBJECT CODE ERRORS ---\n");
                for (String er : generator.getErrors()) trace.append(er).append("\n");
                lastTrace = trace.toString();
                traceDisplay = lastTrace;
                showTrace(traceDisplay);

                int errors = result.getErrors().size() + generator.getErrors().size();
                tabs.setTitleAt(tabs.getTabCount() - 1,
                        errors == 0 ? "Trace / Errors" : "Trace / Errors (" + errors + ")");
                if (errors == 0) {
                    setStatus("Assembly completed. No errors.  Program length = "
                            + Integer.toHexString(result.getProgramLength()).toUpperCase() + " (hex)", false);
                    tabs.setSelectedIndex(0);
                } else {
                    setStatus("Assembly completed with " + errors + " error(s). See the Trace / Errors tab.", true);
                    tabs.setSelectedIndex(tabs.getTabCount() - 1);
                }
            } catch (IOException | RuntimeException ex) {
                lastTrace = "Assembly failed: " + ex.getMessage();
                traceDisplay = "--- ERRORS ---\n" + lastTrace;
                showTrace(traceDisplay);
                tabs.setSelectedIndex(tabs.getTabCount() - 1);
                setStatus("Assembly failed: " + ex.getMessage(), true);
            } finally {
                if (temp != null) {
                    try { Files.deleteIfExists(temp); } catch (IOException ignored) { }
                }
            }
        }

        private void fillIntermediate(PassOneResult result) {
            Set<String> seen = new HashSet<>();
            for (IntermediateLine il : result.getIntermediateLines()) {
                SourceLine s = il.getSourceLine();
                if (s.skip) {
                    intermediateModel.addRow(new Object[]{s.lineNum, "", "", "", "", s.raw.trim(), ""});
                    continue;
                }
                intermediateModel.addRow(new Object[]{
                        s.lineNum,
                        String.format("%06X", il.getAddress()),
                        il.getSize(),
                        s.label, s.opcode, s.operand,
                        String.join("; ", il.getErrors())
                });

                if (s.hasLabel()) {
                    String name = s.label.toUpperCase();
                    boolean duplicate = il.getErrors().stream()
                            .anyMatch(e -> e.startsWith("Duplicate symbol"));
                    if (!duplicate && seen.add(name)) {
                        symbolModel.addRow(new Object[]{name, String.format("%06X", il.getAddress())});
                    }
                }
            }
        }

        private void fillLiterals(PassOneResult result) {
            for (LiteralEntry le : result.getLiteralTable().getAllLiterals()) {
                literalModel.addRow(new Object[]{
                        le.getText(), le.getLength(),
                        le.isPlaced() ? String.format("%06X", le.getAddress()) : "not placed"
                });
            }
        }

        private void fillCorrections(PassOneResult result) {
            for (PassOneResult.CorrectionEvent ev : result.getCorrectionEvents()) {
                StringBuilder addrs = new StringBuilder();
                for (ForwardReference r : ev.getSymbolReferences()) {
                    if (addrs.length() > 0) addrs.append(", ");
                    addrs.append(String.format("%06X (line %d)", r.getAddress(), r.getLineNumber()));
                }
                for (LiteralReference r : ev.getLiteralReferences()) {
                    if (addrs.length() > 0) addrs.append(", ");
                    addrs.append(String.format("%06X (line %d)", r.getAddress(), r.getLineNumber()));
                }
                correctionModel.addRow(new Object[]{ev.getType(), ev.getName(), addrs.toString()});
            }
        }

        private void clearResults() {
            objectPane.setText("");
            rearrangedPane.setText("");
            tracePane.setText("");
            intermediateModel.setRowCount(0);
            symbolModel.setRowCount(0);
            literalModel.setRowCount(0);
            correctionModel.setRowCount(0);
            lastObject = null;
            lastRearranged = "";
            lastTrace = "";
            traceDisplay = "";
            tabs.setTitleAt(tabs.getTabCount() - 1, "Trace / Errors");
        }

        // --------------------------------------------------------------
        // Files
        // --------------------------------------------------------------

        private void openFile() {
            JFileChooser fc = new JFileChooser();
            if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
            File f = fc.getSelectedFile();
            try {
                sourcePane.setText(Files.readString(f.toPath()).replace("\r\n", "\n"));
                sourcePane.setCaretPosition(0);
                baseName = stripExtension(f.getName());
                setStatus("Loaded " + f.getName(), false);
            } catch (IOException ex) {
                error("Could not read file: " + ex.getMessage());
            }
        }

        private void saveSource() {
            JFileChooser fc = new JFileChooser();
            fc.setSelectedFile(new File(baseName + ".txt"));
            if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            try {
                Files.writeString(fc.getSelectedFile().toPath(), sourcePane.getText());
                setStatus("Saved " + fc.getSelectedFile().getName(), false);
            } catch (IOException ex) {
                error("Could not save file: " + ex.getMessage());
            }
        }

        /** Writes <name>_obj.txt, <name>_rearranged.txt, <name>_trace.txt like Main does. */
        private void saveOutputs() {
            if (lastObject == null) {
                error("Press Assemble first (and fix any fatal error).");
                return;
            }
            JFileChooser fc = new JFileChooser();
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            fc.setDialogTitle("Choose output folder");
            if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            Path dir = fc.getSelectedFile().toPath();
            try {
                Files.write(dir.resolve(baseName + "_obj.txt"), lastObject);
                Files.writeString(dir.resolve(baseName + "_rearranged.txt"), lastRearranged);
                Files.writeString(dir.resolve(baseName + "_trace.txt"), lastTrace);
                setStatus("Saved 3 files to " + dir, false);
            } catch (IOException ex) {
                error("Could not save outputs: " + ex.getMessage());
            }
        }

        private static String stripExtension(String name) {
            int dot = name.lastIndexOf('.');
            return dot > 0 ? name.substring(0, dot) : name;
        }

        private void setStatus(String msg, boolean isError) {
            status.setText(msg);
            statusError = isError;
            status.setForeground(isError ? theme.err : theme.ok);
        }

        private void error(String msg) {
            JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
        }

        // --------------------------------------------------------------
        // Theme
        // --------------------------------------------------------------

        void applyTheme() {
            setBackground(theme.bg);
            restyle(this);
            themeBtn.setText(theme.dark ? "Light theme" : "Dark theme");
            status.setForeground(statusError ? theme.err : theme.ok);

            SyntaxHighlighter.highlight(sourcePane.getStyledDocument());
            if (!lastRearranged.isEmpty()) {
                rearrangedPane.setText(lastRearranged);
                SyntaxHighlighter.highlight(rearrangedPane.getStyledDocument());
            }
            if (lastObject != null) showObjectProgram(lastObject);
            if (!traceDisplay.isEmpty()) showTrace(traceDisplay);
            revalidate();
            repaint();
        }

        private void restyle(Component c) {
            if (c instanceof JTextPane) {
                JTextPane tp = (JTextPane) c;
                tp.setBackground(theme.editorBg);
                tp.setForeground(theme.text);
                tp.setCaretColor(theme.text);
                tp.setSelectionColor(theme.selection);
                tp.setSelectedTextColor(theme.selectionText);
            } else if (c instanceof JTable) {
                JTable t = (JTable) c;
                t.setBackground(theme.editorBg);
                t.setForeground(theme.text);
                t.setSelectionBackground(theme.selection);
                t.setSelectionForeground(theme.selectionText);
                JTableHeader h = t.getTableHeader();
                h.setBackground(theme.panel);
                h.setForeground(theme.muted);
            } else if (c instanceof JScrollPane) {
                JScrollPane sp = (JScrollPane) c;
                sp.setBackground(theme.editorBg);
                sp.getViewport().setBackground(theme.editorBg);
            } else if (c instanceof JTabbedPane) {
                c.setBackground(theme.panel);
                c.setForeground(theme.text);
            } else if (c instanceof JLabel) {
                Object role = ((JLabel) c).getClientProperty("role");
                if ("headerLabel".equals(role) || "muted".equals(role)) {
                    c.setForeground(theme.muted);
                }
            } else if (c instanceof JPanel) {
                JPanel p = (JPanel) c;
                Object role = p.getClientProperty("role");
                if ("toolbar".equals(role)) {
                    p.setBackground(theme.toolbar);
                    p.setBorder(BorderFactory.createCompoundBorder(
                            new MatteBorder(0, 0, 1, 0, theme.border), new EmptyBorder(8, 10, 8, 10)));
                } else if ("status".equals(role)) {
                    p.setBackground(theme.toolbar);
                    p.setBorder(BorderFactory.createCompoundBorder(
                            new MatteBorder(1, 0, 0, 0, theme.border), new EmptyBorder(5, 12, 5, 12)));
                } else if ("header".equals(role)) {
                    p.setBackground(theme.panel);
                    p.setBorder(BorderFactory.createCompoundBorder(
                            new MatteBorder(0, 0, 1, 0, theme.border), new EmptyBorder(8, 12, 8, 12)));
                } else if ("sep".equals(role)) {
                    p.setBackground(theme.border);
                } else if ("corner".equals(role)) {
                    p.setBackground(theme.editorBg);
                } else if ("cornerHead".equals(role)) {
                    p.setBackground(theme.panel);
                } else if (p.isOpaque()) {
                    p.setBackground(theme.bg);
                }
            }
            if (c instanceof Container) {
                for (Component child : ((Container) c).getComponents()) {
                    restyle(child);
                }
            }
            c.repaint();
        }

        // --------------------------------------------------------------
        // Colored output
        // --------------------------------------------------------------

        private static void append(JTextPane pane, String text, Color color, boolean bold) {
            StyledDocument d = pane.getStyledDocument();
            try {
                d.insertString(d.getLength(), text, style(color, bold, false));
            } catch (BadLocationException ignored) { }
        }

        private void showObjectProgram(List<String> records) {
            objectPane.setText("");
            for (String r : records) {
                if (r.startsWith("H") && r.length() >= 19) {
                    append(objectPane, "H", theme.label, true);
                    append(objectPane, r.substring(1, 7), theme.text, true);       // name
                    append(objectPane, r.substring(7, 13), theme.number, false);   // start
                    append(objectPane, r.substring(13, 19), theme.warn, false);    // length
                    append(objectPane, r.substring(19), theme.text, false);
                } else if (r.startsWith("T") && r.length() >= 12) {
                    append(objectPane, "T", theme.ok, true);
                    append(objectPane, r.substring(1, 7), theme.number, false);    // start address
                    append(objectPane, r.substring(7, 9), theme.warn, false);      // length
                    append(objectPane, r.substring(9, 12), theme.err, false);      // relocation mask
                    append(objectPane, r.substring(12), theme.text, false);        // object code
                } else if (r.startsWith("E")) {
                    append(objectPane, "E", theme.instruction, true);
                    append(objectPane, r.substring(1), theme.number, false);
                } else {
                    append(objectPane, r, theme.text, false);
                }
                append(objectPane, "\n", theme.text, false);
            }
            objectPane.setCaretPosition(0);
        }

        private void showTrace(String text) {
            tracePane.setText("");
            boolean inErrors = false;
            for (String line : text.split("\n", -1)) {
                Color c = theme.text;
                boolean bold = false;
                if (line.startsWith("---")) {
                    inErrors = line.contains("ERRORS");
                    c = theme.label;
                    bold = true;
                } else if (line.contains("NOT MOVED")) {
                    c = theme.warn;
                } else if (line.contains(": MOVED")) {
                    c = theme.ok;
                } else if (inErrors && !line.trim().isEmpty()) {
                    c = theme.err;
                }
                append(tracePane, line + "\n", c, bold);
            }
            tracePane.setCaretPosition(0);
        }

        // --------------------------------------------------------------
        // Widget helpers
        // --------------------------------------------------------------

        private static JTextPane readOnlyPane() {
            JTextPane p = new NoWrapPane();
            p.setEditable(false);
            p.setFont(MONO);
            return p;
        }

        private static DefaultTableModel model(String... cols) {
            return new DefaultTableModel(cols, 0) {
                @Override public boolean isCellEditable(int r, int c) { return false; }
            };
        }

        private static JTable table(DefaultTableModel m, int errCol, int addrCol, int labelCol,
                                    int opcodeCol, int... widths) {
            JTable t = new JTable(m);
            t.setFont(MONO);
            t.setRowHeight(24);
            t.setShowGrid(false);
            t.setIntercellSpacing(new Dimension(0, 0));
            t.setFillsViewportHeight(true);
            t.setDefaultRenderer(Object.class, new ColoredRenderer(errCol, addrCol, labelCol, opcodeCol));
            JTableHeader h = t.getTableHeader();
            h.setReorderingAllowed(false);
            h.setDefaultRenderer(new HeaderRenderer());
            for (int i = 0; i < widths.length && i < t.getColumnCount(); i++) {
                t.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            }
            return t;
        }

        private static JScrollPane scroll(Component view, boolean tableCorner) {
            JScrollPane sp = new JScrollPane(view);
            sp.setBorder(null);
            sp.setViewportBorder(null);
            sp.getVerticalScrollBar().setUI(new FlatScrollBarUI());
            sp.getHorizontalScrollBar().setUI(new FlatScrollBarUI());
            sp.getVerticalScrollBar().setUnitIncrement(16);
            JPanel corner = new JPanel();
            corner.putClientProperty("role", "corner");
            sp.setCorner(JScrollPane.LOWER_RIGHT_CORNER, corner);
            if (tableCorner) {
                JPanel head = new JPanel();
                head.putClientProperty("role", "cornerHead");
                sp.setCorner(JScrollPane.UPPER_RIGHT_CORNER, head);
            }
            return sp;
        }

        private static JPanel header(String title) {
            JPanel p = new JPanel(new BorderLayout());
            p.putClientProperty("role", "header");
            JLabel l = new JLabel(title);
            l.setFont(UI_FONT.deriveFont(Font.BOLD, 11f));
            l.putClientProperty("role", "headerLabel");
            p.add(l, BorderLayout.WEST);
            return p;
        }

        private static JPanel separator() {
            JPanel s = new JPanel();
            s.putClientProperty("role", "sep");
            s.setPreferredSize(new Dimension(1, 22));
            return s;
        }
    }

    // ==================================================================
    // Custom components
    // ==================================================================

    private static SimpleAttributeSet style(Color c, boolean bold, boolean italic) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setBold(a, bold);
        StyleConstants.setItalic(a, italic);
        return a;
    }

    /** Flat rounded button that follows the theme. */
    static class FlatButton extends JButton {
        private final boolean primary;
        private boolean hover;

        FlatButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setFont(primary ? UI_FONT.deriveFont(Font.BOLD) : UI_FONT);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setBorder(new EmptyBorder(6, 14, 6, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        FlatButton(String text, boolean primary, java.awt.event.ActionListener al) {
            this(text, primary);
            addActionListener(al);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = primary ? (hover ? theme.accentHover : theme.accent)
                                 : (hover ? theme.btnHover : theme.btn);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            g2.dispose();
            setForeground(primary ? Color.WHITE : theme.text);
            super.paintComponent(g);
        }
    }

    /** Flat tabs: accent line on top of the selected tab. */
    static class FlatTabsUI extends BasicTabbedPaneUI {
        @Override
        protected void installDefaults() {
            super.installDefaults();
            tabInsets = new Insets(7, 12, 7, 12);
            selectedTabPadInsets = new Insets(0, 0, 0, 0);
            tabAreaInsets = new Insets(0, 0, 0, 0);
            contentBorderInsets = new Insets(0, 0, 0, 0);
        }

        @Override
        protected void paintTabBackground(Graphics g, int placement, int index,
                                          int x, int y, int w, int h, boolean selected) {
            g.setColor(selected ? theme.editorBg : theme.panel);
            g.fillRect(x, y, w, h);
        }

        @Override
        protected void paintTabBorder(Graphics g, int placement, int index,
                                      int x, int y, int w, int h, boolean selected) {
            if (selected) {
                g.setColor(theme.accent);
                g.fillRect(x, y, w, 2);
            }
        }

        @Override
        protected void paintText(Graphics g, int placement, Font font, FontMetrics metrics,
                                 int index, String title, Rectangle textRect, boolean selected) {
            g.setFont(font);
            g.setColor(selected ? theme.text : theme.muted);
            g.drawString(title, textRect.x, textRect.y + metrics.getAscent());
        }

        @Override
        protected void paintFocusIndicator(Graphics g, int placement, Rectangle[] rects,
                                           int index, Rectangle iconRect, Rectangle textRect,
                                           boolean selected) { }

        @Override
        protected void paintContentBorderTopEdge(Graphics g, int placement, int selectedIndex,
                                                 int x, int y, int w, int h) {
            g.setColor(theme.border);
            g.drawLine(x, y, x + w - 1, y);
        }

        @Override protected void paintContentBorderLeftEdge(Graphics g, int p, int s, int x, int y, int w, int h) { }
        @Override protected void paintContentBorderRightEdge(Graphics g, int p, int s, int x, int y, int w, int h) { }
        @Override protected void paintContentBorderBottomEdge(Graphics g, int p, int s, int x, int y, int w, int h) { }
    }

    /** Thin modern scroll bar. */
    static class FlatScrollBarUI extends BasicScrollBarUI {
        private JButton zero() {
            JButton b = new JButton();
            Dimension d = new Dimension(0, 0);
            b.setPreferredSize(d);
            b.setMinimumSize(d);
            b.setMaximumSize(d);
            return b;
        }

        @Override protected JButton createDecreaseButton(int orientation) { return zero(); }
        @Override protected JButton createIncreaseButton(int orientation) { return zero(); }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            g.setColor(theme.editorBg);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isDragging || isThumbRollover() ? theme.thumbHover : theme.thumb);
            g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 8, 8);
            g2.dispose();
        }

        @Override
        public Dimension getPreferredSize(JComponent c) {
            return new Dimension(12, 12);
        }
    }

    /** Line numbers shown beside the source editor. */
    static class LineNumbers extends JComponent {
        private final JTextPane pane;

        LineNumbers(JTextPane pane) {
            this.pane = pane;
            setOpaque(true);
            setFont(MONO.deriveFont(12f));
            pane.getDocument().addDocumentListener(new DocumentListener() {
                private void update() { SwingUtilities.invokeLater(LineNumbers.this::updateWidth); }
                @Override public void insertUpdate(DocumentEvent e) { update(); }
                @Override public void removeUpdate(DocumentEvent e) { update(); }
                @Override public void changedUpdate(DocumentEvent e) { }
            });
            updateWidth();
        }

        private void updateWidth() {
            int lines = pane.getDocument().getDefaultRootElement().getElementCount();
            int digits = Math.max(2, String.valueOf(lines).length());
            int w = getFontMetrics(getFont()).charWidth('0') * digits + 22;
            Dimension d = new Dimension(w, 1);
            if (!d.equals(getPreferredSize())) {
                setPreferredSize(d);
                revalidate();
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(theme.gutter);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(theme.border);
            g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(getFont());
            g2.setColor(theme.muted);
            FontMetrics fm = g2.getFontMetrics();
            Rectangle clip = g.getClipBounds();
            Element root = pane.getDocument().getDefaultRootElement();
            for (int i = 0; i < root.getElementCount(); i++) {
                try {
                    Rectangle2D r = pane.modelToView2D(root.getElement(i).getStartOffset());
                    if (r == null) continue;
                    int y = (int) r.getY();
                    int h = (int) r.getHeight();
                    if (clip != null && y + h < clip.y) continue;
                    if (clip != null && y > clip.y + clip.height) break;
                    String n = String.valueOf(i + 1);
                    int baseline = y + (h - fm.getHeight()) / 2 + fm.getAscent();
                    g2.drawString(n, getWidth() - 10 - fm.stringWidth(n), baseline);
                } catch (BadLocationException ignored) { }
            }
            g2.dispose();
        }
    }

    /** JTextPane that scrolls horizontally instead of wrapping long lines. */
    static class NoWrapPane extends JTextPane {
        @Override
        public boolean getScrollableTracksViewportWidth() {
            Container p = getParent();
            return p instanceof JViewport && getUI().getPreferredSize(this).width <= p.getWidth();
        }
    }

    // ==================================================================
    // Table renderers
    // ==================================================================

    static class HeaderRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, value, false, false, row, col);
            setBackground(theme.panel);
            setForeground(theme.muted);
            setFont(UI_FONT.deriveFont(Font.BOLD, 12f));
            setBorder(BorderFactory.createCompoundBorder(
                    new MatteBorder(0, 0, 1, 0, theme.border), new EmptyBorder(6, 8, 6, 8)));
            return this;
        }
    }

    static class ColoredRenderer extends DefaultTableCellRenderer {
        private final int errCol, addrCol, labelCol, opcodeCol;

        ColoredRenderer(int errCol, int addrCol, int labelCol, int opcodeCol) {
            this.errCol = errCol;
            this.addrCol = addrCol;
            this.labelCol = labelCol;
            this.opcodeCol = opcodeCol;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                       boolean focus, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, selected, false, row, col);
            setBorder(new EmptyBorder(0, 8, 0, 8));
            if (selected) {
                return c;
            }
            boolean hasError = errCol >= 0
                    && !String.valueOf(t.getValueAt(row, errCol)).isEmpty();
            boolean comment = errCol >= 0
                    && String.valueOf(t.getValueAt(row, addrCol)).isEmpty();

            c.setBackground(hasError ? theme.errorBg
                    : (row % 2 == 0 ? theme.editorBg : theme.stripe));

            Color fg = theme.text;
            int style = Font.PLAIN;
            if (hasError) {
                fg = theme.err;
            } else if (comment) {
                fg = theme.comment;
                style = Font.ITALIC;
            } else if (col == addrCol) {
                fg = theme.number;
            } else if (col == labelCol) {
                fg = theme.label;
                style = Font.BOLD;
            } else if (col == opcodeCol) {
                fg = theme.instruction;
                style = Font.BOLD;
            }
            if ("not placed".equals(String.valueOf(value))) {
                fg = theme.err;
            }
            c.setForeground(fg);
            c.setFont(MONO.deriveFont(style));
            return c;
        }
    }

    // ==================================================================
    // Syntax highlighting for assembly source
    // ==================================================================

    static class SyntaxHighlighter {

        private static final Set<String> DIRECTIVES = Set.of(
                "START", "END", "LTORG", "RESW", "RESB", "WORD", "BYTE");

        private static SimpleAttributeSet DEFAULT, LABEL, INSTRUCTION, DIRECTIVE,
                COMMENT, LITERAL, NUMBER, PUNCT, UNKNOWN;

        private static final Pattern TOKEN = Pattern.compile("\\S+");
        private static final Pattern LITERAL_RE = Pattern.compile("=?[CcXx]'[^']*'");
        private static final Pattern NUMBER_RE = Pattern.compile("(?<![A-Za-z_0-9])[0-9][0-9A-Fa-f]*");
        private static final Pattern PUNCT_RE = Pattern.compile("[#@,=]");

        private static void buildStyles() {
            DEFAULT = style(theme.text, false, false);
            LABEL = style(theme.label, true, false);
            INSTRUCTION = style(theme.instruction, true, false);
            DIRECTIVE = style(theme.directive, true, false);
            COMMENT = style(theme.comment, false, true);
            LITERAL = style(theme.literal, false, false);
            NUMBER = style(theme.number, false, false);
            PUNCT = style(theme.punct, true, false);
            UNKNOWN = style(theme.err, true, false);
            StyleConstants.setUnderline(UNKNOWN, true);
        }

        static void highlight(StyledDocument doc) {
            buildStyles();
            try {
                String text = doc.getText(0, doc.getLength());
                doc.setCharacterAttributes(0, text.length(), DEFAULT, true);
                int pos = 0;
                for (String line : text.split("\n", -1)) {
                    highlightLine(doc, line, pos);
                    pos += line.length() + 1;
                }
            } catch (BadLocationException ignored) { }
        }

        private static boolean isMnemonic(String word) {
            String w = word.toUpperCase();
            if (w.startsWith("+") || w.startsWith("&")) {
                w = w.substring(1);
            }
            return AssemblyReader.MNEMONICS.contains(w);
        }

        private static boolean isDirective(String word) {
            return DIRECTIVES.contains(word.toUpperCase());
        }

        private static void paint(StyledDocument doc, int from, int len, SimpleAttributeSet a) {
            if (len > 0) {
                doc.setCharacterAttributes(from, len, a, true);
            }
        }

        private static void highlightLine(StyledDocument doc, String line, int base) {
            // comment: a '.' that is not inside quotes (same rule as AssemblyReader)
            int commentAt = -1;
            boolean inQuote = false;
            for (int i = 0; i < line.length(); i++) {
                char ch = line.charAt(i);
                if (ch == '\'') inQuote = !inQuote;
                if (ch == '.' && !inQuote) { commentAt = i; break; }
            }
            int end = commentAt >= 0 ? commentAt : line.length();
            if (commentAt >= 0) {
                paint(doc, base + commentAt, line.length() - commentAt, COMMENT);
            }

            Matcher m = TOKEN.matcher(line.substring(0, end));
            int index = 0;
            while (m.find()) {
                String tok = m.group();
                int start = m.start();
                if (index == 0 && !isMnemonic(tok)) {
                    paint(doc, base + start, tok.length(), LABEL);   // first word = label
                } else {
                    SimpleAttributeSet a = isDirective(tok) ? DIRECTIVE
                            : (isMnemonic(tok) ? INSTRUCTION : UNKNOWN);
                    paint(doc, base + start, tok.length(), a);
                    highlightOperand(doc, line, base, m.end(), end);   // rest = operand
                    break;
                }
                index++;
            }
        }

        private static void highlightOperand(StyledDocument doc, String line, int base, int from, int to) {
            if (from >= to) return;
            String operand = line.substring(from, to);
            colorMatches(doc, NUMBER_RE, operand, base + from, NUMBER);
            colorMatches(doc, PUNCT_RE, operand, base + from, PUNCT);
            colorMatches(doc, LITERAL_RE, operand, base + from, LITERAL);
        }

        private static void colorMatches(StyledDocument doc, Pattern p, String s, int offset,
                                         SimpleAttributeSet a) {
            Matcher m = p.matcher(s);
            while (m.find()) {
                paint(doc, offset + m.start(), m.end() - m.start(), a);
            }
        }
    }
}
