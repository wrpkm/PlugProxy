package plugproxy.util;

/*
 * (c) Copyright 2001 - Christopher A. Longo
 * ======================================
 *
 * PlugProxy is free software; you can redistribute this file and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 */

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Parses command-line options into a map of names and values.
 *
 * <p>An argument beginning with {@code '-'} is an option. The next argument
 * is its value when it does not begin with {@code '-'}; otherwise, the option
 * has the value {@code "true"}.</p>
 *
 * @author Christopher A. Longo
 * @version 1.03 01.09.2001
 */
public class CommandLineParser
{
    private static final Logger LOGGER =
            Logger.getLogger(CommandLineParser.class.getName());

    private final Map<String, String> map = new HashMap<>();

    /**
     * Creates a parser and parses the supplied arguments.
     *
     * @param args the command-line arguments to parse
     */
    public CommandLineParser(String[] args)
    {
        parseArgs(args);
    }

    /**
     * Returns the value associated with a parameter.
     *
     * @param param the parameter name
     * @return the parameter value, or {@code null} if the parameter was not
     *         supplied
     */
    public String getParameter(String param)
    {
        return map.get(param);
    }

    /**
     * Tests whether a parameter was supplied.
     *
     * @param name the parameter name
     * @return {@code true} if the parameter was supplied; {@code false}
     *         otherwise
     */
    public boolean containsParameter(String name)
    {
        return map.containsKey(name);
    }

    /**
     * Returns a string representation of the parsed parameter map.
     *
     * @return a string representation of the parameter map
     */
    public String toString()
    {
        return map.toString();
    }


    /**
     * Parses command-line arguments and stores the resulting options.
     *
     * <p>Each argument beginning with {@code '-'} becomes an option name with
     * the leading dash removed. When the following argument does not begin
     * with {@code '-'}, it becomes the option's value and is consumed;
     * otherwise the option is assigned the value {@code "true"}.</p>
     *
     * @param args the command-line arguments to parse
     */
    protected void parseArgs(String[] args)
    {
        int index = 0;
        while (index < args.length)
        {
            String argument = args[index];
            if (!argument.startsWith("-"))
            {
                index++;
                continue;
            }

            String name = argument.replaceFirst("-", "");
            boolean hasValue = index + 1 < args.length
                    && !args[index + 1].startsWith("-");
            map.put(name, hasValue ? args[index + 1] : "true");
            index += hasValue ? 2 : 1;
        }
    }

    /**
     * Prints the parsed command-line parameters.
     *
     * @param args the command-line arguments to parse
     */
    public static void main(String[] args)
    {
        if (LOGGER.isLoggable(Level.INFO))
            LOGGER.log(Level.INFO, new CommandLineParser(args).toString());
    }
}