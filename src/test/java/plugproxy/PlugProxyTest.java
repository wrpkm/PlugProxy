package plugproxy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Answers.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

class PlugProxyTest
{
    private final PlugProxy proxy = mock(PlugProxy.class,
            withSettings().defaultAnswer(CALLS_REAL_METHODS));

    @Test
    void parseCommandLineReadsRequiredConnectionParameters()
    {
        Parameters parameters = proxy.parseCommandLine(
                new String[]{"example.com", "8080", "9000"});

        assertAll(
                () -> assertEquals("example.com", parameters.host),
                () -> assertEquals(8080, parameters.remotePort),
                () -> assertEquals(9000, parameters.localPort),
                () -> assertFalse(parameters.verbose),
                () -> assertFalse(parameters.sniff),
                () -> assertFalse(parameters.hex));
    }

    @Test
    void parseCommandLineReadsModeOptions()
    {
        Parameters parameters = proxy.parseCommandLine(
                new String[]{"example.com", "8080", "9000", "-v", "-s", "-h"});

        assertAll(
                () -> assertTrue(parameters.verbose),
                () -> assertTrue(parameters.sniff),
                () -> assertTrue(parameters.hex));
    }

    @Test
    void parseCommandLineReadsInputAndOutputDelayOptions()
    {
        Parameters parameters = proxy.parseCommandLine(new String[]{
                "example.com", "8080", "9000",
                "-id", "-if", "3", "-it", "250",
                "-od", "-of", "4", "-ot", "500"});

        assertAll(
                () -> assertTrue(parameters.inDelay),
                () -> assertEquals(3, parameters.inDelayFrequency),
                () -> assertEquals(250L, parameters.inDelayTime),
                () -> assertTrue(parameters.outDelay),
                () -> assertEquals(4, parameters.outDelayFrequency),
                () -> assertEquals(500L, parameters.outDelayTime));
    }

    @Test
    void parseCommandLineReadsLoggingOptions()
    {
        Parameters parameters = proxy.parseCommandLine(
                new String[]{"example.com", "8080", "9000",
                        "-lg", "proxy.log", "-a"});

        assertAll(
                () -> assertEquals("proxy.log", parameters.logFilename),
                () -> assertTrue(parameters.logAppend));
    }

}
