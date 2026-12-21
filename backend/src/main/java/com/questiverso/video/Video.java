package com.questiverso.video;

import java.util.UUID;

import org.hibernate.annotations.Formula;
import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Immutable
@Table(name = "videos")
public class Video {

	@Id
	private UUID id;

	@Column(name = "owner_id")
	private UUID ownerId;

	private String status;

	@Column(name = "duration_ms")
	private Integer durationMs;

	private Integer width;

	private Integer height;

	@Formula("captions IS NOT NULL")
	private boolean captioned;

	@Formula("review_status = 'pending'")
	private boolean reviewing;

	protected Video() {
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getStatus() {
		return status;
	}

	public Integer getDurationMs() {
		return durationMs;
	}

	public Integer getWidth() {
		return width;
	}

	public Integer getHeight() {
		return height;
	}

	public boolean isCaptioned() {
		return captioned;
	}

	public boolean isReviewing() {
		return reviewing;
	}

}
