# PlugProxy Design Document

## 1. Purpose

PlugProxy is a Java TCP/IP forwarding proxy. It accepts TCP connections on a
local port, opens a corresponding TCP connection to a configured remote host
and port, and relays bytes in both directions.

The project provides:

- A command-line application for unattended or scripted use.
- A Swing graphical interface for interactive configuration and data inspection.
- Optional traffic sniffing in text or hexadecimal format.
- Optional periodic delays for request and response traffic.
- Optional timestamped activity logging.
- A Maven build that produces an executable JAR and a distributable ZIP.

This document describes the current implementation. It distinguishes
implemented behavior from recommendations for future work.

## 2. Goals and Non-Goals

### 2.1 Goals

- Forward arbitrary TCP byte streams without interpreting application protocol
  content.
- Support multiple simultaneous client connections.
- Provide a simple command-line interface and a graphical interface.
- Make traffic observable through console output, GUI panes, or a log file.
- Allow controlled delay insertion for testing and debugging.
- Keep the application self-contained, with no runtime dependencies beyond the
  Java 21 platform.

### 2.2 Non-Goals

- HTTP proxy semantics, URL routing, or HTTP header rewriting.
- TLS termination, certificate management, or encrypted proxying.
- Authentication, authorization, or access control.
- Load balancing, failover, or remote endpoint discovery.
- A persistent control API or external configuration service.
- Protocol-aware inspection or payload modification.
- Guaranteed delivery, replay, or message-level reliability.

## 3. System Context

PlugProxy is a process-local TCP relay. It sits between a client application and
a configured upstream TCP server.

```mermaid
flowchart LR
    Client[Client TCP socket]
    Upstream[Upstream server TCP socket]

    subgraph Proxy[PlugProxy process]
        Listener[Local ServerSocket]
        ForwarderA[Client to upstream forwarder]
        ForwarderB[Upstream to client forwarder]
        Output[Console / GUI / log]
    end

    Client --> Listener
    Listener --> ForwarderA
    Listener --> ForwarderB
    ForwarderA --> Upstream
    Upstream --> ForwarderB
    ForwarderB --> Client
    ForwarderA --> Output
    ForwarderB --> Output
```

The application has one configured upstream endpoint:

- `host`: upstream hostname or IP address.
- `remotePort`: upstream TCP port.
- `localPort`: local TCP listening port.

Each accepted client connection creates a separate upstream socket and two
independent forwarding tasks:

- Client-to-upstream traffic.
- Upstream-to-client traffic.

The proxy does not establish an upstream connection until a local client has
connected.

## 4. Architecture Overview

The implementation has four main layers:

1. **Entry and configuration**
   - [`PlugProxy`](src/main/java/plugproxy/PlugProxy.java) parses command-line
     arguments and starts the command-line runtime.
   - [`PlugProxyGui`](src/main/java/plugproxy/PlugProxyGui.java) provides the
     Swing configuration and observation interface.
   - [`CommandLineParser`](src/main/java/plugproxy/util/CommandLineParser.java)
     turns option arguments into a name/value map.

2. **Configuration model**
   - [`Parameters`](src/main/java/plugproxy/Parameters.java) is a mutable
     configuration object shared by the entry point, GUI, and listener.

3. **Network runtime**
   - [`PlugProxyListener`](src/main/java/plugproxy/PlugProxyListener.java)
     owns the local `ServerSocket`, accepts clients, creates upstream sockets,
     and starts forwarding tasks.

4. **Output helpers**
   - [`HexDump`](src/main/java/plugproxy/util/HexDump.java) formats byte buffers
     as 16-byte hexadecimal and printable-ASCII lines.

The code is intentionally small and direct. The listener is the network
orchestration boundary; the entry points configure it and consume its events.

### 4.1 Component Relationships

```mermaid
flowchart TD
    CLI[PlugProxy.main]
    GUI[PlugProxyGui.main]
    Params[Parameters]
    UI[Swing frame and UI fields]
    Listener[PlugProxyListener]
    ServerSocket[ServerSocket localPort]
    Accept[Accept client]
    UpstreamSocket[Socket host, remotePort]
    Forwarders[Two PlugProxyThread tasks]
    Events[ActionEvent notifications]

    CLI -->|Parse command line| Params
    CLI -->|Create listener| Listener
    GUI -->|Create Swing frame| UI
    GUI -->|Parse optional arguments| UI
    UI -->|Start button| Params
    UI -->|Start listener| Listener
    Params --> Listener
    Listener --> ServerSocket
    ServerSocket --> Accept
    Accept --> UpstreamSocket
    Accept --> Forwarders
    Listener --> Events
    UI -->|Register ActionListener| Events
```

## 5. Configuration Model

`Parameters` is a mutable container with public fields. It contains endpoint,
mode, delay, and logging settings.

| Field | Meaning |
| --- | --- |
| `host` | Upstream hostname or IP address |
| `remotePort` | Upstream TCP port |
| `localPort` | Local TCP listening port |
| `verbose` | Enable informational console events |
| `sniff` | Enable payload observation |
| `hex` | Format sniffed payloads as hexadecimal |
| `inDelay` | Enable request-side delay processing |
| `inDelayFrequency` | Number of request chunks between delays |
| `inDelayTime` | Request delay duration in milliseconds |
| `outDelay` | Enable response-side delay processing |
| `outDelayFrequency` | Number of response chunks between delays |
| `outDelayTime` | Response delay duration in milliseconds |
| `logFilename` | Optional activity log path |
| `logAppend` | Append to an existing log rather than truncate it |

The field names `inDelay` and `outDelay` reflect the command-line terminology:

- `inDelay` controls client-to-upstream request traffic.
- `outDelay` controls upstream-to-client response traffic.

The GUI labels these controls "Incoming" and "Outgoing," which describes the
traffic from the proxy's point of view. The implementation's direction constants
are internal transport labels and should not be treated as public configuration
semantics.

## 6. Command-Line Design

The executable entry point is `plugproxy.PlugProxy`.

### 6.1 Invocation

```text
PlugProxy [-g] host remote-port local-port [options]
```

When the first argument is `-g`, `main` strips it and creates `PlugProxyGui`.
Otherwise, it creates `PlugProxy`, which parses the command line and starts a
listener.

### 6.2 Positional Arguments

The first three arguments are required:

1. Remote host.
2. Remote port.
3. Local port.

The command-line parser does not parse positional arguments itself. `PlugProxy`
reads them directly from the argument array.

### 6.3 Options

| Option | Value | Behavior |
| --- | --- | --- |
| `-v` | none | Enable verbose informational output |
| `-s` | none | Enable traffic sniffing |
| `-h` | none | Use hexadecimal payload formatting |
| `-id` | none | Enable request delay |
| `-if` | integer | Request chunks between delays |
| `-it` | long | Request delay duration in milliseconds |
| `-od` | none | Enable response delay |
| `-of` | integer | Response chunks between delays |
| `-ot` | long | Response delay duration in milliseconds |
| `-lg` | filename | Enable timestamped activity logging |
| `-a` | none | Append to an existing log |
| `?` or `-help` | none | Print usage and exit |

`CommandLineParser` identifies options by a leading `-`. If the next argument
does not begin with `-`, it is consumed as the option value. Otherwise, the
option receives the string `"true"`. Duplicate options use the last value.

### 6.4 Validation

The current parser:

- Requires at least three arguments.
- Converts ports with `Integer.parseInt`.
- Converts delay values with `Integer.parseInt` and `Long.parseLong`.
- Prints usage and exits for missing required arguments or a help request.
- Treats a parsed port of zero as invalid.

Port conversion failures are currently ignored during the initial parse, which
can result in a later usage exit. Invalid delay values or malformed option
values can propagate as `NumberFormatException`.

### 6.5 Console Event Rendering

When verbose or sniffing is enabled, `PlugProxy` registers an `ActionListener`
on the listener.

For each event:

- `EVENT_INFO` is shown when verbose mode is enabled.
- `EVENT_DATA` is shown when sniffing is enabled.
- `STREAM_IN` and `STREAM_OUT` select the directional prefix.
- A timestamp is printed for every rendered event.
- Sniffed payloads are emitted after a newline.

The listener's `toString()` is printed as a ready message in verbose mode.

## 7. Swing GUI Design

`PlugProxyGui` is a single-frame Swing application. It uses Swing components
directly and keeps runtime state in the frame instance.

### 7.1 UI Sections

The frame contains:

- Remote host and port fields.
- Local port field.
- Optional log filename and append checkbox.
- Request delay checkbox, frequency, and duration.
- Response delay checkbox, frequency, and duration.
- Request and response text panes.
- Quiet mode, line wrap, and hexadecimal mode checkboxes.
- Status label.
- Clear and Start/Stop buttons.

The request pane displays client-to-upstream traffic. The response pane displays
upstream-to-client traffic.

### 7.2 GUI Validation

`DocumentListener` callbacks recompute whether the Start button should be
enabled.

The Start button is enabled only when:

- Host, remote port, and local port fields are non-empty.
- Remote and local ports parse as integers.
- Enabled request-delay fields contain a valid integer frequency and long
  duration.
- Enabled response-delay fields contain a valid integer frequency and long
  duration.

The GUI does not enforce port ranges or positive delay values. Numeric parsing
is the only validation performed.

### 7.3 GUI Lifecycle

When Start is pressed:

1. Copy UI values into `Parameters`.
2. Disable configuration controls.
3. Set status to "Listening.....".
4. Open a temporary socket to the configured upstream endpoint to verify it.
5. Create `PlugProxyListener`.
6. Register an event listener for request and response panes.

The temporary verification socket is closed immediately. The listener then
creates a fresh upstream socket for each accepted client.

When Stop is pressed:

1. Change the button and status.
2. Call `PlugProxyListener.stop()`.
3. Re-enable configuration controls.

Window close exits the JVM with status `-1`.

### 7.4 GUI Event Rendering

The GUI event listener responds only to `EVENT_DATA`. For each payload event:

- `STREAM_IN` is appended to the response pane.
- `STREAM_OUT` is appended to the request pane.
- A timestamp is added before the payload.
- The caret is moved to the end of the pane.

The GUI does not render informational connection lifecycle events.

### 7.5 GUI Startup Arguments

`PlugProxyGui.parseCommandLine` accepts the first three arguments as host,
remote port, and local port. It maps supported options into UI fields:

- `-id`, `-if`, `-it`
- `-od`, `-of`, `-ot`
- `-lg`, `-a`
- `-s`, `-h`

The GUI's quiet checkbox is selected when `-s` is absent. This means sniffing
is enabled by default in the GUI unless quiet mode is selected.

## 8. Network Runtime Design

`PlugProxyListener` owns the listener socket and the set of active forwarding
tasks.

### 8.1 Construction

Construction:

1. Stores the supplied `Parameters`.
2. Creates `ServerSocket(params.localPort)`.
3. Opens `FileOutputStream` when a log filename is configured.
4. Creates a named, non-daemon platform thread for the accept loop.
5. Starts the accept thread.

The listener socket binds to all local addresses because `ServerSocket(int)`
is used without an explicit bind address.

The platform accept thread is named `PlugProxyListener`. It is non-daemon, so a
normal command-line process remains alive while listening.

### 8.2 Accept Loop

The accept loop runs until `enabled` becomes false:

```mermaid
flowchart TD
    Start([Start accept loop])
    Enabled{enabled is true?}
    Accept[client = listener.accept]
    Connect[server = new Socket host, remotePort]
    StartRequest[Start client-to-upstream forwarder]
    StartResponse[Start upstream-to-client forwarder]
    Stop([Exit accept loop])

    Start --> Enabled
    Enabled -->|Yes| Accept
    Accept --> Connect
    Connect --> StartRequest
    StartRequest --> StartResponse
    StartResponse --> Enabled
    Enabled -->|No| Stop
```

The accept loop is synchronous. It does not use a thread pool or asynchronous
socket APIs. A remote connection attempt blocks the accept loop until the
socket connect completes or fails.

### 8.3 Per-Connection Forwarding

For each accepted client:

- One upstream socket is created.
- One `PlugProxyThread` forwards from the upstream socket to the client.
- One `PlugProxyThread` forwards from the client socket to the upstream socket.
- Each forwarding task runs on a virtual thread.
- The task set is stored in a concurrent set so it can be stopped.

The two tasks are not explicitly paired or coordinated. Each task independently
reads, writes, observes, delays, and cleans up its sockets.

### 8.4 Byte-Forwarding Algorithm

Each forwarding task repeatedly:

1. Reads up to 4096 bytes from its source stream.
2. Applies the configured delay policy.
3. Writes timestamped bytes to the optional log.
4. Writes the bytes to the destination stream.
5. Emits a sniff event when sniffing is enabled.
6. Repeats until end-of-stream or shutdown.

The forwarding loop is raw byte transport. It performs no framing, encoding,
protocol parsing, or modification.

### 8.5 Direction Mapping

The internal direction constants are:

| Constant | Source | Destination |
| --- | --- | --- |
| `STREAM_IN` | Upstream server | Local client |
| `STREAM_OUT` | Local client | Upstream server |

The listener creates the two tasks with this mapping:

- `STREAM_IN`: upstream `Socket` -> client `Socket`.
- `STREAM_OUT`: client `Socket` -> upstream `Socket`.

The configuration delay mapping is:

- `inDelay`: applied to `STREAM_OUT`, the request path.
- `outDelay`: applied to `STREAM_IN`, the response path.

This mapping is intentional for the command-line option semantics:

- `-id` / `-if` / `-it` control request delay.
- `-od` / `-of` / `-ot` control response delay.

### 8.6 Delay Policy

Delay processing uses a per-forwarder chunk counter.

For each read chunk:

1. Increment the counter.
2. If the counter is below the configured frequency, continue.
3. At the configured frequency, emit a delay event, write a delay log entry,
   sleep for the configured duration, and reset the counter.

The frequency is therefore a chunk frequency, not a byte frequency. A read can
return fewer than 4096 bytes, and chunk boundaries are determined by
`InputStream.read`.

Delay values are not range checked. A frequency of zero or a negative duration
can cause behavior that is not useful or valid.

### 8.7 Shutdown

`stop()`:

1. Sets `enabled` to false.
2. Closes the listener socket.
3. Calls `disable()` on every tracked forwarding task.
4. Clears the task set.

Each forwarding task's `disable()` closes its streams and sockets. The normal
forwarding loop also performs cleanup when a read fails or reaches end-of-stream.

Cleanup:

- Flushes the destination output stream.
- Closes destination output.
- Closes source input.
- Closes destination socket.
- Closes source socket.
- Removes itself from the active task set.
- Emits a connection-terminated event.

Socket and stream close errors are logged at `FINE` level and are otherwise
ignored.

### 8.8 Threading Model

The runtime uses:

- One non-daemon platform thread for `ServerSocket.accept()`.
- One virtual thread per forwarding direction.
- A concurrent set for active forwarding tasks.
- A shared `FileOutputStream` protected by synchronization.

Virtual threads are suitable for the blocking socket I/O used by the forwarding
tasks. The accept thread remains platform-backed because it is the listener's
long-running orchestration thread.

The listener's `enabled` flag is `volatile`, providing visibility across the
accept and forwarding threads.

## 9. Event and Observation Design

`PlugProxyListener` exposes observations through `java.awt.event.ActionListener`.
This reuses the AWT event API but does not require an AWT event dispatch thread.

The event modifier is a bit mask:

| Modifier | Meaning |
| --- | --- |
| `EVENT_INFO` | Connection lifecycle or informational event |
| `EVENT_DATA` | Payload or delay event |
| `STREAM_IN` | Upstream-to-client direction |
| `STREAM_OUT` | Client-to-upstream direction |

`fireEvent()` creates an `ActionEvent` and sends it to the registered listener.
The listener is stored as an `AWTEventMulticaster`, allowing multiple listeners.
Listener registration and removal are synchronized.

Events are emitted for:

- Connection establishment.
- Connection termination.
- Sniffed payload data.
- Delay sleep messages.

The event API is a local observation mechanism. It is not a durable message bus,
and event delivery is synchronous on the forwarding thread.

## 10. Logging and Sniffing

### 10.1 Sniffing

When `params.sniff` is true, each successfully written read chunk produces a
`EVENT_DATA`.

Payload formatting:

- Text mode: `new String(buffer, 0, length, UTF_8)`.
- Hex mode: `HexDump.toHex(buffer, length)`.

Text mode does not preserve arbitrary binary data because bytes are decoded as
UTF-8. Hex mode is suitable for arbitrary binary traffic.

### 10.2 Activity Log

When `logFilename` is non-empty, the listener opens a `FileOutputStream` in
append or truncate mode.

For every forwarded chunk, the log receives:

```text
[yyyy-MM-dd HH:mm:ss.SSS]
<raw bytes>
```

The raw bytes are written without a separator or encoding conversion. The
timestamp is UTF-8 text.

When a delay occurs, the log receives:

```text
[yyyy-MM-dd HH:mm:ss.SSS]

Outgoing Sleep for: <milliseconds>ms
```

or the corresponding incoming delay label.

The log stream is shared by all forwarding tasks and synchronized for each
write. A failed log write is reported at `WARNING` level, but forwarding
continues.

### 10.3 Hex Dump Format

`HexDump.toHex` produces lines of up to 16 bytes:

- Two-digit uppercase hexadecimal bytes.
- A dash separator after byte 8 when another line follows.
- A two-space gap before printable ASCII.
- Printable ASCII characters from byte values 32 through 127.
- A dot for non-printable bytes.
- A newline after each line.

The helper accepts a buffer and a size, and formats only the first `size`
bytes.

## 11. Build, Packaging, and Deployment

### 11.1 Build Configuration

The Maven project:

- Uses Java source and target level 21.
- Uses UTF-8 source encoding.
- Builds artifact `plugproxy.jar`.
- Uses JUnit Jupiter 5.11.4 for tests.
- Uses Mockito 5.14.2 for tests.
- Configures `plugproxy.PlugProxy` as the JAR manifest main class.

The Maven compiler plugin is configured with source and target 21.

### 11.2 Test Execution

`mvn test` compiles and runs the JUnit 5 test suite.

The tests cover:

- Command-line parameter parsing.
- GUI argument parsing and validation.
- Listener construction, event notification, removal, and shutdown.
- Hex dump formatting.
- Utility option parsing.

The current tests do not perform a complete end-to-end TCP forwarding test.

### 11.3 Distribution ZIP

The Maven assembly plugin creates `PlugProxy.zip` in the project root during
`package`. The archive contains:

- `plugproxy.jar`
- `README.txt`
- `COPYING.txt`
- `plugproxy.bat`
- `pluggui.bat`

The JAR contains the compiled classes and `plug.gif`.

### 11.4 Windows Launchers

The repository includes Windows batch launchers:

- `plugproxy.bat`: run the command-line JAR.
- `pluggui.bat`: run the GUI with `javaw`.
- `test-plugproxy.bat`: package and run the command-line application.
- `test-plugproxy-gui.bat`: package and launch the GUI.

The test launchers default to localhost, remote port 8080, local port 9000,
verbose mode, and sniffing.

## 12. Error Handling

### 12.1 Startup Errors

`PlugProxy` declares `IOException`, so listener socket creation and log file
opening errors propagate to `main`.

The GUI catches broad `Exception` during startup, logs a severe error, and
shows a dialog. It does not restore controls or reset `isRunning` after the
failure.

### 12.2 Accept and Connection Errors

An `IOException` in the accept loop sets `enabled` to false and logs at `FINE`.
The listener does not emit a user-visible error event for this condition.

An upstream connection failure occurs inside `acceptConnection()` and is caught
by the accept loop. It therefore stops the listener's accept loop, not only the
failed client attempt.

### 12.3 Forwarding Errors

An `IOException` while reading or writing a forwarding stream is logged at
`FINE`. The task then performs cleanup and emits a connection-terminated event.

An output stream write failure can leave the paired direction running until its
own socket read terminates. There is no explicit cross-direction cancellation.

### 12.4 Logging Errors

Log write failures are logged at `WARNING`. The forwarding task continues.

### 12.5 Resource Cleanup

The listener closes the server socket on stop. Individual forwarding tasks
close both streams and both sockets. Cleanup errors are logged at `FINE`.

The optional log stream is opened by the listener but is not explicitly closed
by `stop()`. It remains owned by the listener instance and stays open until
process teardown or another explicit close operation.

## 13. Security and Operational Considerations

PlugProxy is a local forwarding utility, not a security boundary.

- It listens on all local interfaces by default.
- It does not authenticate clients or upstream endpoints.
- It does not validate upstream TLS certificates because it does not perform
  TLS.
- It exposes raw payloads when sniffing is enabled.
- It writes raw payloads to a log file when logging is enabled.
- It does not restrict the maximum number of simultaneous connections.
- It does not cap memory use or connection lifetime.
- It does not redact secrets in logs or GUI output.
- It does not protect log files or GUI output from local access.

Operators should bind to a trusted host or network, avoid sniffing sensitive
traffic, and protect log files and process access.

## 14. Scalability and Performance

The design is suitable for development, debugging, and low-volume forwarding.

Strengths:

- Virtual threads scale better than platform threads for blocked socket I/O.
- Each connection has independent forwarding tasks.
- Raw byte forwarding avoids protocol parsing overhead.
- A 4096-byte buffer limits per-read allocation.

Constraints:

- The accept loop is synchronous and a remote connect can block new accepts.
- A separate upstream socket is created for every client.
- Every sniffed chunk is formatted and delivered synchronously.
- GUI text area updates happen on the forwarding thread.
- Logging uses a shared synchronized stream.
- No connection count, bandwidth, or lifetime limits exist.
- No backpressure exists beyond TCP socket buffering and blocking writes.

## 15. Current Implementation Constraints

The design document should preserve these known constraints when changing the
project:

1. `Parameters` is mutable and not thread-safe by design.
2. The listener captures a `Parameters` reference, but the configuration is
   expected to remain unchanged after listener creation.
3. The GUI uses a broad `Exception` catch and can leave UI state inconsistent
   after startup failure.
4. The listener's log stream is not explicitly closed by `stop()`.
5. The accept loop stops on any accept or remote-connect `IOException`.
6. A remote connection failure stops acceptance for all clients.
7. A forwarding task does not cancel its paired task when one direction ends.
8. Text sniffing decodes arbitrary bytes as UTF-8.
9. Validation permits zero or negative delay values and out-of-range ports.
10. The GUI's event listener updates Swing components from forwarding threads
    rather than the Swing event dispatch thread.
11. The GUI's `startListener()` verifies the remote host with a temporary socket
    before constructing the listener.
12. The listener does not expose a structured lifecycle or error API.

## 16. Test Strategy

### 16.1 Existing Unit Tests

The current test suite is organized by component:

- `PlugProxyTest`: command-line configuration parsing.
- `PlugProxyGuiTest`: GUI argument parsing and start-button validation.
- `PlugProxyListenerTest`: listener construction, event delivery, listener
  removal, string representation, and socket closure.
- `CommandLineParserTest`: option values, switches, duplicate options,
  consumed values, and map rendering.
- `HexDumpTest`: empty, partial, exact-line, multi-line, printable, and
  non-printable hex formatting.

### 16.2 Recommended End-to-End Tests

Future tests should create local loopback servers and verify:

- Bidirectional byte forwarding.
- Multiple simultaneous clients.
- Large payloads spanning multiple read chunks.
- Binary payloads.
- Remote connection failure behavior.
- Listener stop behavior.
- Request and response delay frequency.
- Append and truncate log behavior.
- Sniff event direction and formatting.
- GUI update behavior on the Swing event dispatch thread.

An end-to-end test should avoid relying on external network hosts.

## 17. Recommended Evolution

The following changes would improve correctness and maintainability without
changing the core forwarding concept.

### 17.1 Introduce an Immutable Configuration

Replace public mutable `Parameters` fields with a constructor or builder that
produces an immutable configuration. This would make listener behavior explicit
and prevent GUI changes from affecting a running listener.

### 17.2 Separate Network Runtime from Presentation

Introduce a small listener lifecycle API with:

- `start()`
- `stop()`
- `isRunning()`
- Structured startup and runtime errors
- A stable event or callback interface

The CLI and GUI could then use the same runtime contract without depending on
AWT event classes.

### 17.3 Improve Lifecycle and Pairing

For each accepted client:

- Create a connection object that owns both forwarding directions.
- Close the upstream and client sockets when either direction terminates.
- Cancel and join both tasks during shutdown.
- Track connection state for diagnostics.

This would prevent orphaned directions and make stop behavior deterministic.

### 17.4 Move GUI Updates to the EDT

Use `SwingUtilities.invokeLater` or a Swing-specific event dispatcher to append
payloads to text areas. This preserves thread safety for Swing components.

### 17.5 Add Explicit Validation

Validate:

- Port range from 1 to 65535.
- Positive delay frequency.
- Non-negative or positive delay duration.
- Non-empty host.
- A valid, writable log path.

Surface validation errors through the CLI and GUI instead of relying on
exceptions or silent conversion failures.

### 17.6 Make Accept and Connect Errors Independent

Run remote connection attempts without blocking the accept loop, or handle
connection failures per client. A failed upstream connection should not stop
all future local accepts.

### 17.7 Add Resource Ownership

Close the log stream when the listener stops. Use try-with-resources for any
newly opened resource and define the listener's resource ownership clearly.

### 17.8 Add a Structured Observable API

Replace the AWT event modifier bit mask with typed events or callbacks:

- `ConnectionEstablished`
- `ConnectionTerminated`
- `PayloadObserved`
- `DelayApplied`
- `ListenerFailed`

This would remove presentation coupling and make event direction explicit.

### 17.9 Improve Binary and Log Formats

For binary traffic:

- Preserve raw bytes in the log.
- Add explicit direction and length metadata.
- Avoid text decoding in sniffing.
- Consider a binary or structured log format.

## 18. Acceptance Criteria

The current project can be considered compliant with the design when:

- It binds the configured local port and accepts TCP clients.
- It connects each client to the configured remote host and port.
- It forwards bytes in both directions without protocol interpretation.
- It supports multiple simultaneous clients.
- It parses command-line and GUI configuration consistently.
- It emits expected console, GUI, or log observations.
- It applies request and response delays at the configured chunk frequency.
- It closes resources on stop and connection termination.
- It produces an executable JAR and distributable ZIP with Maven.
- It passes the existing JUnit test suite.

## 19. Source Map

| Area | Source |
| --- | --- |
| CLI entry point and command-line parsing | [`PlugProxy.java`](src/main/java/plugproxy/PlugProxy.java) |
| Configuration model | [`Parameters.java`](src/main/java/plugproxy/Parameters.java) |
| Network listener and forwarding | [`PlugProxyListener.java`](src/main/java/plugproxy/PlugProxyListener.java) |
| Swing interface | [`PlugProxyGui.java`](src/main/java/plugproxy/PlugProxyGui.java) |
| Generic option parser | [`CommandLineParser.java`](src/main/java/plugproxy/util/CommandLineParser.java) |
| Hex dump helper | [`HexDump.java`](src/main/java/plugproxy/util/HexDump.java) |
| Maven build | [`pom.xml`](pom.xml) |
| Distribution assembly | [`plugproxy.xml`](src/assembly/plugproxy.xml) |
| User documentation | [`README.md`](README.md) |

