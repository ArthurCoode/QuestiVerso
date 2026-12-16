package com.questiverso.lab;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.List;

record LabEvent(long seq, Instant at, byte[] payload) {

	static final int HEADER_BYTES = Long.BYTES + Long.BYTES + Integer.BYTES;

	int size() {
		return HEADER_BYTES + payload.length;
	}

	static byte[] encode(List<LabEvent> events) {
		ByteArrayOutputStream out = new ByteArrayOutputStream(events.stream().mapToInt(LabEvent::size).sum());
		for (LabEvent event : events) {
			ByteBuffer header = ByteBuffer.allocate(HEADER_BYTES);
			header.putLong(event.seq()).putLong(event.at().toEpochMilli()).putInt(event.payload().length);
			out.writeBytes(header.array());
			out.writeBytes(event.payload());
		}
		return out.toByteArray();
	}

}
