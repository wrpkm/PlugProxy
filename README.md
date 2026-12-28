# PlugProxy

PlugProxy is a Java TCP/IP forwarding proxy. It listens on a local port and
forwards connections to a remote host and port.

## Requirements

- Java 21 or newer
- Maven

## Build and test

```sh
mvn test
```

Build the distributable ZIP with:

```sh
mvn package
```

The package is written to `PlugProxy.zip` in the project root.

To build and launch PlugProxy for testing on Windows, run:

```bat
test-plugproxy.bat
```

The launcher uses `localhost`, remote port `8080`, local port `9000`,
verbose mode, and sniffing by default. Pass arguments to override the defaults:

```bat
test-plugproxy.bat example.com 80 8080 -v -s
```

To build and launch the graphical interface for testing on Windows, run:

```bat
test-plugproxy-gui.bat
```

GUI arguments are passed to the application unchanged:

```bat
test-plugproxy-gui.bat example.com 80 8080
```

## Command-line usage

```sh
java -cp target/classes plugproxy.PlugProxy host remote-port local-port [options]
```

The command-line options are:

- `-v`: enable verbose messages
- `-s`: enable sniffing
- `-h`: display sniffed data in hexadecimal format
- `-id -if <frequency> -it <milliseconds>`: enable incoming delay
- `-od -of <frequency> -ot <milliseconds>`: enable outgoing delay
- `-lg <filename>`: write proxy activity to a log file
- `-a`: append to an existing log file
- `-g`: start the graphical interface

Example:

```sh
java -cp target/classes plugproxy.PlugProxy www.example.com 80 8080 -v
```

## Graphical interface

Start the Swing interface with:

```sh
java -cp target/classes plugproxy.PlugProxy -g
```

The interface supports configuring the remote host, ports, delays, logging,
sniffing, hexadecimal output, and line wrapping.

## Project history

PlugProxy 2.0 added graphical-interface support, activity logging, and
configurable incoming and outgoing delay settings.
