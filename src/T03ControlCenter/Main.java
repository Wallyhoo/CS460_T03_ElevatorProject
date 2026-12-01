package T03ControlCenter;

import T05CommandCenter.command.BusConnection;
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

        // Same arguments as every other program: no arguments = start our own bus on 6004
        // linked to the router at localhost:5555; "routerHost routerPort [busPort]";
        // or "--connect busHost busPort" to use an existing bus.
        BusConnection bus = BusConnection.open(6004, args);
        String busHost = bus.host;
        int busPort = bus.port;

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
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.DOOR_STATUS, Topics.ELEVATOR_1));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.DOOR_STATUS, Topics.ELEVATOR_2));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.DOOR_STATUS, Topics.ELEVATOR_3));
        Protocol.writeMessage(out, Message.of(Protocol.SUBSCRIBE, Topics.DOOR_STATUS, Topics.ELEVATOR_4));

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
                sb.ConfirmCabinStatus(0);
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
                sb.ConfirmCabinStatus(1);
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
                sb.ConfirmCabinStatus(2);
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
                sb.ConfirmCabinStatus(3);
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
            for (int id = 1; id <= 4; id++) {
                while (true) {
                    Protocol.writeMessage(out, Message.of(Protocol.GET, Topics.DOOR_STATUS, id));
                    Message m = Protocol.readMessage(in);
                    if (m == null) throw new EOFException("Bus closed the connection");
                    if (m.topic() == Protocol.NO_MESSAGE) break;

                    sb.AddDoorStatus(
                            id - 1,
                            m.flag(1),  // Fully open
                            m.flag(2),  // Fully closed
                            m.flag(3)  // Obstructed
                    );
                }
            }

            // 3. Publish your own state whenever it changes
            // 3. Publish your own state whenever it changes
            ReturnMessages msg;
            while ((msg = outgoingMessages.poll()) != null) {
                // Elevators are numbered 0-3 inside the control center and 1-4 on the bus, hence the + 1.
                try {
                    switch (msg) {
                        case ReturnMessages.GOTO g -> Protocol.writeMessage(out, Message.gotoFloor(g.ElevatorNum() + 1, g.FloorNum()));
                        case ReturnMessages.ServiceFloor s -> Protocol.writeMessage(out, Message.service(s.ElevatorNum() + 1, s.FloorNum()));
                        case ReturnMessages.ClearRequest c -> {
                            Protocol.writeMessage(out, Message.clearRequest(c.FloorNum(), c.Direction()));
                            sb.RemoveHallRequest(c.FloorNum(), c.Direction());
                        }
                        case ReturnMessages.ClearButtons b -> {
                            Protocol.writeMessage(out, Message.clearButtons(b.ElevatorNum() + 1, b.ButtonNum()));
                            sb.RemoveCabinRequest(b.ElevatorNum(), b.ButtonNum());
                        }
                        case ReturnMessages.DoorCommand d -> Protocol.writeMessage(out, Message.doorCommand(d.ElevatorNum() + 1, d.Open()));
                    }
                } catch (IllegalArgumentException e) {
                    // A bad value must not stop the control center: report it and drop that message.
                    System.err.println("Control center dropped an invalid message " + msg + ": " + e.getMessage());
                }
            }

            if (sb.isDirty()) latestState.UpdateState(sb.BuildNewState());

            Thread.sleep(100);
        }
    }
}
