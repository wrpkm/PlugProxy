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

/**
 * Mutable configuration for PlugProxy.
 *
 * <p>Contains network endpoints, operational modes, delay settings, and
 * logging options.</p>
 */
public final class Parameters
{
    /** The remote host to which data is forwarded. */
    public String host;

    /** The remote host port to which data is forwarded. */
    public int remotePort;

    /** The local port on which connections are accepted. */
    public int localPort;

    /** Whether verbose informational messages are enabled. */
    public boolean verbose;

    /** Whether data sniffing is enabled. */
    public boolean sniff;

    /** Whether sniffed data is displayed in hexadecimal format. */
    public boolean hex;

    /** Whether outgoing data delay is enabled. */
    public boolean outDelay;

    /** The number of outgoing data chunks between delays. */
    public int outDelayFrequency;

    /** The outgoing data delay duration in milliseconds. */
    public long outDelayTime;

    /** Whether incoming data delay is enabled. */
    public boolean inDelay;

    /** The number of incoming data chunks between delays. */
    public int inDelayFrequency;

    /** The incoming data delay duration in milliseconds. */
    public long inDelayTime;

    /** The filename used for proxy activity logging. */
    public String logFilename;

    /** Whether log output is appended to an existing file. */
    public boolean logAppend;
}