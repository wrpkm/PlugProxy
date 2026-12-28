package plugproxy;

/*
 * (c) Copyright 2001,2002 - Christopher A. Longo
 * ======================================
 *
 * PlugProxy is free software; you can redistribute this file and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 */

import plugproxy.util.HexDump;

import java.awt.AWTEventMulticaster;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Forwards TCP/IP data between a local listener and a remote host.
 *
 * @author Christopher A. Longo (cal@cloud9.net)
 * @version 2.00 06.27.2002
 */
public class PlugProxyListener implements Runnable
{
    private static final Logger LOGGER =
            Logger.getLogger(PlugProxyListener.class.getName());
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    /** Configuration used by this listener. */
    private final Parameters params;
    /** Thread that accepts incoming connections. */
    private final Thread runner;
    /** Server socket that accepts local connections. */
    private final ServerSocket listener;
    /** Listener for proxy events. */
    private ActionListener actionListener;
    /** Optional proxy activity log. */
    private final FileOutputStream logStream;
    /** Whether the listener is enabled. */
    private volatile boolean enabled = true;

    /** Event modifier for informational messages. */
    public static final int EVENT_INFO = 0x01;
    /** Event modifier for sniffed data. */
    public static final int EVENT_DATA = 0x02;
    /** Event modifier for incoming data. */
    public static final int STREAM_IN = 0x04;
    /** Event modifier for outgoing data. */
    public static final int STREAM_OUT = 0x08;

    /** Forwarding threads managed by this listener. */
    private final Set<PlugProxyThread> forwardingThreads =
            ConcurrentHashMap.newKeySet();

    /**
     * Creates a listener and starts accepting connections.
     *
     * @param params proxy configuration
     * @throws IOException if the listener socket or log file cannot be opened
     */
    public PlugProxyListener(Parameters params) throws IOException
    {
        this.params = params;
        listener = new ServerSocket(params.localPort);

        if (params.logFilename != null && !params.logFilename.isEmpty())
            logStream = new FileOutputStream(params.logFilename,
                    params.logAppend);
        else
            logStream = null;

        runner = Thread.ofPlatform().daemon(false)
                .name("PlugProxyListener").unstarted(this);
        runner.start();
    }

    /**
     * Accepts connections and starts forwarding threads.
     */
    @Override
    public void run()
    {
        while (enabled)
        {
            try
            {
                acceptConnection();
            }
            catch (IOException e)
            {
                enabled = false;
                LOGGER.log(Level.FINE, "Listener stopped", e);
            }
        }
    }

    private void acceptConnection() throws IOException
    {
        Socket client = listener.accept();
        Socket server = new Socket(params.host, params.remotePort);

        startForwarder(client.toString(), server, client, STREAM_IN);
        startForwarder(server.toString(), client, server, STREAM_OUT);
    }

    private void startForwarder(String name, Socket source, Socket dest,
            int direction) throws IOException
    {
        PlugProxyThread forwardingThread =
                new PlugProxyThread(name, source, dest, direction);
        forwardingThreads.add(forwardingThread);
        Thread.ofVirtual().name(name).start(forwardingThread);
    }

    /**
     * Stops accepting connections and shuts down forwarding threads.
     */
    public void stop()
    {
        enabled = false;

        try
        {
            listener.close();
        }
        catch (IOException e)
        {
            LOGGER.log(Level.FINE, "Unable to close listener", e);
        }

        for (PlugProxyThread thread : forwardingThreads)
            thread.disable();
        forwardingThreads.clear();
    }

    /**
     * Fires an event to the registered listener.
     *
     * @param s event details
     * @param modifier event type and stream modifiers
     */
    protected void fireEvent(String s, int modifier)
    {
        if (actionListener != null)
        {
            ActionEvent event = new ActionEvent(this,
                    ActionEvent.ACTION_PERFORMED, s, modifier);
            actionListener.actionPerformed(event);
        }
    }

    /**
     * Adds an action listener.
     *
     * @param l listener to add
     */
    public synchronized void addActionListener(ActionListener l)
    {
        if (l != null)
            actionListener = AWTEventMulticaster.add(actionListener, l);
    }

    /**
     * Removes an action listener.
     *
     * @param l listener to remove
     */
    public synchronized void removeActionListener(ActionListener l)
    {
        if (l != null)
            actionListener = AWTEventMulticaster.remove(actionListener, l);
    }

    /**
     * Returns a description of the proxy connection.
     *
     * @return the local and remote endpoint description
     */
    @Override
    public String toString()
    {
        try
        {
            return InetAddress.getLocalHost() + ":" + params.localPort + "->"
                    + params.host + ":" + params.remotePort;
        }
        catch (UnknownHostException e)
        {
            LOGGER.log(Level.WARNING, "Unable to determine local host", e);
            return "";
        }
    }

    /**
     * Forwards data between a source and destination socket.
     */
    class PlugProxyThread implements Runnable
    {
        /** Size of the forwarding buffer. */
        private static final int BUFFER_SIZE = 4096;
        /** Buffer used to read and forward data. */
        private final byte[] buffer = new byte[BUFFER_SIZE];
        /** Thread name used in events. */
        private final String name;
        /** Source input stream. */
        private InputStream in;
        /** Destination output stream. */
        private OutputStream out;
        /** Stream direction, either {@link #STREAM_IN} or {@link #STREAM_OUT}. */
        private final int direction;
        /** Source socket. */
        private Socket source;
        /** Destination socket. */
        private Socket dest;

        /**
         * Creates a forwarding thread.
         *
         * @param name thread name
         * @param source source socket
         * @param dest destination socket
         * @param direction stream direction
         * @throws IOException if a socket stream cannot be opened
         */
        public PlugProxyThread(String name, Socket source, Socket dest,
                int direction) throws IOException
        {
            this.name = name;
            this.source = source;
            this.dest = dest;
            in = source.getInputStream();
            out = dest.getOutputStream();
            this.direction = direction;
        }

        /**
         * Forwards data from the source socket to the destination socket.
         */
        @Override
        public void run()
        {
            fireEvent(name + ": Connection established.",
                    EVENT_INFO | direction);

            try
            {
                forwardData();
            }
            catch (IOException e)
            {
                LOGGER.log(Level.FINE, "Connection stream closed", e);
            }
            finally
            {
                cleanUp();
                forwardingThreads.remove(this);
                fireEvent(name + ": Connection terminated.",
                        EVENT_INFO | direction);
            }
        }

        private void forwardData() throws IOException
        {
            int frequency = 0;
            int length;

            while (enabled && (length = in.read(buffer)) != -1)
            {
                frequency = applyDelay(frequency);
                writeDataLog(buffer, length);
                out.write(buffer, 0, length);
                fireSniffEvent(length);
            }
        }

        private int applyDelay(int frequency)
        {
            boolean outgoing = direction == STREAM_IN && params.outDelay;
            boolean incoming = direction == STREAM_OUT && params.inDelay;
            if (!outgoing && !incoming)
                return frequency;

            int configuredFrequency = outgoing
                    ? params.outDelayFrequency : params.inDelayFrequency;
            long delayTime = outgoing
                    ? params.outDelayTime : params.inDelayTime;
            String delayType = outgoing ? "Outgoing" : "Incoming";

            frequency++;
            if (frequency < configuredFrequency)
                return frequency;

            fireEvent("Sleeping for: " + delayTime + "ms\n",
                    EVENT_DATA | direction);
            writeDelayLog(delayType, delayTime);
            sleep(delayTime);
            return 0;
        }

        private void sleep(long delayTime)
        {
            try
            {
                Thread.sleep(delayTime);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                LOGGER.log(Level.FINE, "Delay interrupted", e);
            }
        }

        private void writeDataLog(byte[] buffer, int length)
        {
            if (logStream == null)
                return;

            synchronized (logStream)
            {
                try
                {
                    logStream.write(("[" + getTimestamp() + "]\n")
                            .getBytes(StandardCharsets.UTF_8));
                    logStream.write(buffer, 0, length);
                }
                catch (IOException e)
                {
                    LOGGER.log(Level.WARNING, "Unable to write proxy log", e);
                }
            }
        }

        private void writeDelayLog(String delayType, long delayTime)
        {
            if (logStream == null)
                return;

            synchronized (logStream)
            {
                try
                {
                    String entry = "\n[" + getTimestamp() + "]\n"
                            + "\n" + delayType + " Sleep for: "
                            + delayTime + "ms\n";
                    logStream.write(entry.getBytes(StandardCharsets.UTF_8));
                }
                catch (IOException e)
                {
                    LOGGER.log(Level.WARNING, "Unable to write delay log", e);
                }
            }
        }

        private void fireSniffEvent(int length)
        {
            if (!params.sniff)
                return;

            String data = params.hex
                    ? HexDump.toHex(buffer, length) + '\n'
                    : new String(buffer, 0, length, StandardCharsets.UTF_8);
            fireEvent(data, EVENT_DATA | direction);
        }

        /**
         * Stops forwarding and closes the connection streams.
         */
        public void disable()
        {
            cleanUp();
        }

        /**
         * Closes the streams and sockets.
         */
        private void cleanUp()
        {
            flushQuietly(out);
            closeQuietly(out);
            closeQuietly(in);
            closeQuietly(dest);
            closeQuietly(source);

            in = null;
            out = null;
            source = null;
            dest = null;
        }

        private void flushQuietly(OutputStream stream)
        {
            if (stream == null)
                return;

            try
            {
                stream.flush();
            }
            catch (IOException e)
            {
                LOGGER.log(Level.FINE, "Unable to flush connection stream", e);
            }
        }

        private void closeQuietly(AutoCloseable closeable)
        {
            if (closeable == null)
                return;

            try
            {
                closeable.close();
            }
            catch (Exception e)
            {
                LOGGER.log(Level.FINE, "Unable to close connection resource", e);
            }
        }
    }

    private static String getTimestamp()
    {
        return DATE_FORMAT.format(LocalDateTime.now(ZoneId.systemDefault()));
    }
}
