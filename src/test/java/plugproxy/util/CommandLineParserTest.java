package plugproxy.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CommandLineParserTest
{
    @Spy
    private CommandLineParser parser = new CommandLineParser(new String[0]);

    @Test
    void constructorParsesOptionWithValue()
    {
        CommandLineParser parser = new CommandLineParser(
                new String[]{"-host", "localhost", "-port", "8080"});

        assertAll(
                () -> assertTrue(parser.containsParameter("host")),
                () -> assertTrue(parser.containsParameter("port")),
                () -> assertEquals("localhost", parser.getParameter("host")),
                () -> assertEquals("8080", parser.getParameter("port")));
    }

    @Test
    void constructorParsesSwitchWithoutValueAsTrue()
    {
        CommandLineParser parser = new CommandLineParser(
                new String[]{"-verbose", "-debug"});

        assertAll(
                () -> assertTrue(parser.containsParameter("verbose")),
                () -> assertTrue(parser.containsParameter("debug")),
                () -> assertEquals("true", parser.getParameter("verbose")),
                () -> assertEquals("true", parser.getParameter("debug")));
    }

    @Test
    void constructorIgnoresArgumentsWithoutLeadingDash()
    {
        CommandLineParser parser = new CommandLineParser(
                new String[]{"positional", "-name", "value"});

        assertAll(
                () -> assertFalse(parser.containsParameter("positional")),
                () -> assertTrue(parser.containsParameter("name")),
                () -> assertEquals("value", parser.getParameter("name")));
    }

    @Test
    void constructorConsumesOptionValue()
    {
        CommandLineParser parser = new CommandLineParser(
                new String[]{"-mode", "safe", "ignored"});

        assertAll(
                () -> assertEquals("safe", parser.getParameter("mode")),
                () -> assertFalse(parser.containsParameter("ignored")));
    }

    @Test
    void duplicateOptionUsesLastValue()
    {
        CommandLineParser parser = new CommandLineParser(
                new String[]{"-mode", "safe", "-mode", "fast"});

        assertEquals("fast", parser.getParameter("mode"));
    }

    @Test
    void missingParameterReturnsNull()
    {
        CommandLineParser parser = new CommandLineParser(new String[0]);

        assertAll(
                () -> assertFalse(parser.containsParameter("missing")),
                () -> assertNull(parser.getParameter("missing")));
    }

    @Test
    void toStringReturnsParsedParameterMap()
    {
        CommandLineParser parser = new CommandLineParser(
                new String[]{"-host", "localhost", "-verbose"});
        String representation = parser.toString();

        assertAll(
                () -> assertTrue(representation.contains("host=localhost")),
                () -> assertTrue(representation.contains("verbose=true")));
    }

    @Test
    void parseArgsUsesMockitoSpyAndUpdatesParser()
    {
        String[] args = {"-name", "value", "-verbose"};

        parser.parseArgs(args);

        verify(parser).parseArgs(args);
        assertAll(
                () -> assertEquals("value", parser.getParameter("name")),
                () -> assertEquals("true", parser.getParameter("verbose")));
    }
}
