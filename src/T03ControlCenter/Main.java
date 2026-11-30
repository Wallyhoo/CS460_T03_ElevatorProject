package T03ControlCenter;

import SoftwareBus.MessageBus;
import SoftwareBus.SoftwareBusServer;
import Utilities.Topics;
import Utilities.Message;
import Utilities.Protocol;

import java.io.*;
import java.net.ConnectException;
import java.net.Socket;

public class Main {

    public static void main(String[] args) throws Exception {

        StateBuilder sb = new StateBuilder();
        LatestState latestState = new LatestState();
        OutgoingMessages outgoingMessages = new OutgoingMessages();

        ControlCenterManager ccm = new ControlCenterManager(latestState, outgoingMessages);
        Thread decisionThread = new Thread(() -> {
            try { ccm.run(); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }, "decision");
        decisionThread.setDaemon(true);
        decisionThread.start();

        String busHost = "localhost";
        int busPort = 1133;

        if (args.length == 2) {
            busHost = args[0];
            busPort = Integer.parseInt(args[1]);
        } else {
            int port = busPort;
            Thread busThread = new Thread(() -> {
                try {
                    new SoftwareBusServer(port, new MessageBus()).start();
                } catch (IOException e) {
                    System.err.println("Software Bus stopped: " + e);
                }
            }, "software-bus");
            busThread.setDaemon(true);
            busThread.start();
        }

        // Connect, retrying for up to ~5 s while the bus starts
        Socket socket = null;
        for (int attempt = 1; socket == null; attempt++) {
            try {
                socket = new Socket(busHost, busPort);
            } catch (ConnectException e) {
                if (attempt == 50) throw e;
                Thread.sleep(100);
            }
        }
        socket.setSoTimeout(5000);
        InputStream in = socket.getInputStream();
        OutputStream out = socket.getOutputStream();

        // 1. Subscribe to everything you need before doing anything else
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.FIRE, Topics.ALL));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.KEY, Topics.ELEVATOR_1));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.KEY, Topics.ELEVATOR_2));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.KEY, Topics.ELEVATOR_3));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.KEY, Topics.ELEVATOR_4));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.CABIN_STATUS, Topics.ELEVATOR_1));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.CABIN_STATUS, Topics.ELEVATOR_2));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.CABIN_STATUS, Topics.ELEVATOR_3));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.CABIN_STATUS, Topics.ELEVATOR_4));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.UP_CALL, Topics.NONE));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.DOWN_CALL, Topics.NONE));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.CABIN_CALL, Topics.ELEVATOR_1));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.CABIN_CALL, Topics.ELEVATOR_2));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.CABIN_CALL, Topics.ELEVATOR_3));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.CABIN_CALL, Topics.ELEVATOR_4));

        while (true) {
            // 2. Drain each subscription: GET until NO_MESSAGE
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.FIRE, Topics.ALL));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send Bytes
                boolean fireOn = m.flag(1);
                sb.setFire(fireOn);
            }

            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.KEY, Topics.ELEVATOR_1));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                boolean keyOn = m.flag(1);
                sb.setKey(0, keyOn);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.KEY, Topics.ELEVATOR_2));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                boolean keyOn = m.flag(1);
                sb.setKey(1, keyOn);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.KEY, Topics.ELEVATOR_3));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                boolean keyOn = m.flag(1);
                sb.setKey(2, keyOn);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.KEY, Topics.ELEVATOR_4));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                boolean keyOn = m.flag(1);
                sb.setKey(3, keyOn);
            }

            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.CABIN_STATUS, Topics.ELEVATOR_1));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send Bytes
                boolean stopped = m.flag(1);
                int floor = m.payload(2);
                int direction = m.payload(3);

                sb.AddStopped(0, stopped);
                sb.AddCabinLocation(0, floor);
                sb.AddCabinDirection(0, direction);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.CABIN_STATUS, Topics.ELEVATOR_2));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send Bytes
                boolean stopped = m.flag(1);
                int floor = m.payload(2);
                int direction = m.payload(3);

                sb.AddStopped(1, stopped);
                sb.AddCabinLocation(1, floor);
                sb.AddCabinDirection(1, direction);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.CABIN_STATUS, Topics.ELEVATOR_3));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send Bytes
                boolean stopped = m.flag(1);
                int floor = m.payload(2);
                int direction = m.payload(3);

                sb.AddStopped(2, stopped);
                sb.AddCabinLocation(2, floor);
                sb.AddCabinDirection(2, direction);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.CABIN_STATUS, Topics.ELEVATOR_4));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send Bytes
                boolean stopped = m.flag(1);
                int floor = m.payload(2);
                int direction = m.payload(3);

                sb.AddStopped(3, stopped);
                sb.AddCabinLocation(3, floor);
                sb.AddCabinDirection(3, direction);
            }

            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.UP_CALL, Topics.NONE));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                int floor = m.payload(1);

                sb.AddUpRequest(floor);
            }

            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.DOWN_CALL, Topics.NONE));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                int floor = m.payload(1);

                sb.AddDownRequest(floor);
            }

            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.CABIN_CALL, Topics.ELEVATOR_1));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                int floor = m.payload(1);

                sb.AddCabinRequest(0, floor);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.CABIN_CALL, Topics.ELEVATOR_2));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                int floor = m.payload(1);

                sb.AddCabinRequest(1, floor);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.CABIN_CALL, Topics.ELEVATOR_3));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                int floor = m.payload(1);

                sb.AddCabinRequest(2, floor);
            }
            while (true) {
                Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.CABIN_CALL, Topics.ELEVATOR_4));
                Message m = Protocol.readMessage(in);
                if (m == null) throw new EOFException("Bus closed the connection");
                if (m.topic() == Protocol.NO_MESSAGE) break;

                // Send bytes
                int floor = m.payload(1);

                sb.AddCabinRequest(3, floor);
            }

            // 3. Publish your own state whenever it changes
            ReturnMessages msg;
            while ((msg = outgoingMessages.poll()) != null) {
                switch (msg) {
                    case ReturnMessages.GOTO g -> Protocol.writeMessage(out, Message.gotoFloor(g.ElevatorNum(), g.FloorNum()));
                    case ReturnMessages.ServiceFloor s -> Protocol.writeMessage(out, Message.service(s.ElevatorNum(), s.FloorNum()));
                    case ReturnMessages.ClearRequest c -> {
                        Protocol.writeMessage(out, Message.clearRequest(c.FloorNum(), c.Direction()));
                        sb.RemoveHallRequest(c.FloorNum(), c.Direction());
                    }
                    case ReturnMessages.ClearButtons b -> {
                        Protocol.writeMessage(out, Message.clearButtons(b.ElevatorNum(), b.ButtonNum()));
                        sb.RemoveCabinRequest(b.ElevatorNum(), b.ButtonNum());
                    }
                }
            }

            if (sb.isDirty()) latestState.UpdateState(sb.BuildNewState());

            Thread.sleep(100);
        }
    }
}
