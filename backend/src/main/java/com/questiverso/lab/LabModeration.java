package com.questiverso.lab;

import java.util.UUID;

import org.springframework.stereotype.Component;

@Component
public class LabModeration {

	private final LabRepository labs;

	private final LabRooms rooms;

	LabModeration(LabRepository labs, LabRooms rooms) {
		this.labs = labs;
		this.rooms = rooms;
	}

	public boolean exists(UUID labId) {
		return labs.exists(labId);
	}

	public boolean hide(UUID labId) {
		boolean hidden = labs.hide(labId);
		if (hidden) {
			rooms.close(labId);
		}
		return hidden;
	}

	public boolean restore(UUID labId) {
		return labs.restore(labId);
	}

	public boolean end(UUID labId) {
		boolean ended = labs.end(labId);
		if (ended) {
			rooms.close(labId);
		}
		return ended;
	}

	public void separate(UUID one, UUID other) {
		labs.findLiveHostedBy(one).forEach(labId -> rooms.kick(labId, other));
		labs.findLiveHostedBy(other).forEach(labId -> rooms.kick(labId, one));
	}

	public void disconnect(UUID userId) {
		rooms.disconnect(userId);
	}

}
