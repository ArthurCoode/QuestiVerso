package com.questiverso.lab;

import java.util.UUID;

interface LabBus {

	byte EVENTS = 1;

	byte FRAME = 2;

	byte PRESENCE = 3;

	byte CLOSE = 4;

	byte KICK = 5;

	byte DISCONNECT = 6;

	boolean distributed();

	void publish(byte kind, UUID labId, byte[] payload);

	void listen(Listener listener);

	interface Listener {

		void receive(byte kind, UUID labId, String instance, byte[] payload);

	}

}
