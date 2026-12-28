package plugproxy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JTextField;
import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Answers.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

class PlugProxyGuiTest
{
    private PlugProxyGui gui;
    private JButton startButton;
    private JTextField hostUI;
    private JTextField hostPortUI;
    private JTextField localPortUI;
    private JCheckBox inDelayUI;
    private JTextField inDelayFrequencyUI;
    private JTextField inDelayTimeUI;
    private JCheckBox outDelayUI;
    private JTextField outDelayFrequencyUI;
    private JTextField outDelayTimeUI;
    private JCheckBox logAppendUI;
    private JTextField logFilenameUI;
    private JCheckBox hexModeUI;
    private JCheckBox quietModeUI;

    @BeforeEach
    void setUp() throws Exception
    {
        gui = mock(PlugProxyGui.class,
                withSettings().defaultAnswer(CALLS_REAL_METHODS));

        startButton = new JButton();
        hostUI = new JTextField();
        hostPortUI = new JTextField();
        localPortUI = new JTextField();
        inDelayUI = new JCheckBox();
        inDelayFrequencyUI = new JTextField();
        inDelayTimeUI = new JTextField();
        outDelayUI = new JCheckBox();
        outDelayFrequencyUI = new JTextField();
        outDelayTimeUI = new JTextField();
        logAppendUI = new JCheckBox();
        logFilenameUI = new JTextField();
        hexModeUI = new JCheckBox();
        quietModeUI = new JCheckBox();

        setField("startButton", startButton);
        setField("hostUI", hostUI);
        setField("hostPortUI", hostPortUI);
        setField("localPortUI", localPortUI);
        setField("inDelayUI", inDelayUI);
        setField("inDelayFrequencyUI", inDelayFrequencyUI);
        setField("inDelayTimeUI", inDelayTimeUI);
        setField("outDelayUI", outDelayUI);
        setField("outDelayFrequencyUI", outDelayFrequencyUI);
        setField("outDelayTimeUI", outDelayTimeUI);
        setField("logAppendUI", logAppendUI);
        setField("logFilenameUI", logFilenameUI);
        setField("hexModeUI", hexModeUI);
        setField("quietModeUI", quietModeUI);
    }

    @Test
    void parseCommandLinePopulatesConnectionAndModeFields()
    {
        gui.parseCommandLine(new String[]{
                "example.com", "8080", "9000",
                "-id", "-if", "3", "-it", "250",
                "-od", "-of", "4", "-ot", "500",
                "-lg", "proxy.log", "-a", "-s", "-h"});

        assertAll(
                () -> assertEquals("example.com", hostUI.getText()),
                () -> assertEquals("8080", hostPortUI.getText()),
                () -> assertEquals("9000", localPortUI.getText()),
                () -> assertTrue(inDelayUI.isSelected()),
                () -> assertEquals("3", inDelayFrequencyUI.getText()),
                () -> assertEquals("250", inDelayTimeUI.getText()),
                () -> assertTrue(outDelayUI.isSelected()),
                () -> assertEquals("4", outDelayFrequencyUI.getText()),
                () -> assertEquals("500", outDelayTimeUI.getText()),
                () -> assertEquals("proxy.log", logFilenameUI.getText()),
                () -> assertTrue(logAppendUI.isSelected()),
                () -> assertFalse(quietModeUI.isSelected()),
                () -> assertTrue(hexModeUI.isSelected()));
    }

    @Test
    void parseCommandLineIgnoresIncompleteArguments()
    {
        hostUI.setText("unchanged");

        gui.parseCommandLine(new String[]{"example.com", "8080"});

        assertEquals("unchanged", hostUI.getText());
    }

    @Test
    void documentEventEnablesStartForValidRequiredFields()
    {
        hostUI.setText("example.com");
        hostPortUI.setText("8080");
        localPortUI.setText("9000");

        gui.insertUpdate(null);

        assertTrue(startButton.isEnabled());
    }

    @Test
    void documentEventDisablesStartForInvalidPortOrDelay()
    {
        hostUI.setText("example.com");
        hostPortUI.setText("not-a-port");
        localPortUI.setText("9000");

        gui.insertUpdate(null);
        assertFalse(startButton.isEnabled());

        hostPortUI.setText("8080");
        inDelayUI.setSelected(true);
        inDelayFrequencyUI.setText("2");
        inDelayTimeUI.setText("invalid");

        gui.removeUpdate(null);
        assertFalse(startButton.isEnabled());
    }

    private void setField(String name, Object value) throws Exception
    {
        Field field = PlugProxyGui.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(gui, value);
    }
}
