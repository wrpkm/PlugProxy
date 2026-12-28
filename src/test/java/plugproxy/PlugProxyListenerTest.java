package plugproxy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.ServerSocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class PlugProxyListenerTest
{
    private PlugProxyListener listener;

    @BeforeEach
    void setUp() throws IOException
    {
        Parameters parameters = new Parameters();
        parameters.host = "localhost";
        parameters.remotePort = 8080;
        parameters.localPort = 0;
        parameters.logFilename = "";

        listener = new PlugProxyListener(parameters);
    }

    @AfterEach
    void tearDown()
    {
        listener.stop();
    }

    @Test
    void constructorCreatesListener()
    {
        assertNotNull(listener);
    }

    @Test
    void fireEventNotifiesRegisteredListener()
    {
        ActionListener actionListener = mock(ActionListener.class);
        listener.addActionListener(actionListener);

        listener.fireEvent("Test message", PlugProxyListener.EVENT_INFO
                | PlugProxyListener.STREAM_IN);

        ArgumentCaptor<ActionEvent> eventCaptor =
                ArgumentCaptor.forClass(ActionEvent.class);
        verify(actionListener).actionPerformed(eventCaptor.capture());

        ActionEvent event = eventCaptor.getValue();
        assertEquals(listener, event.getSource());
        assertEquals("Test message", event.getActionCommand());
        assertEquals(PlugProxyListener.EVENT_INFO
                | PlugProxyListener.STREAM_IN, event.getModifiers());
    }

    @Test
    void removeActionListenerStopsNotifications()
    {
        ActionListener actionListener = mock(ActionListener.class);
        listener.addActionListener(actionListener);
        listener.removeActionListener(actionListener);

        listener.fireEvent("Ignored", PlugProxyListener.EVENT_DATA);

        verify(actionListener, never()).actionPerformed(
                org.mockito.ArgumentMatchers.any(ActionEvent.class));
    }

    @Test
    void toStringIncludesLocalAddressAndConfiguredPorts()
            throws IOException
    {
        String expected = InetAddress.getLocalHost() + ":0->localhost:8080";

        assertEquals(expected, listener.toString());
    }

    @Test
    void stopClosesServerSocket() throws Exception
    {
        Field listenerField = PlugProxyListener.class
                .getDeclaredField("listener");
        listenerField.setAccessible(true);
        ServerSocket serverSocket =
                (ServerSocket) listenerField.get(listener);

        listener.stop();

        assertTrue(serverSocket.isClosed());
    }
}
