package com.questiverso.quest;

import java.time.Instant;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.hibernate.annotations.Formula;
import org.hibernate.annotations.UuidGenerator;

import com.questiverso.user.User;
import com.questiverso.video.Video;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "quests")
public class Quest {

	@Id
	@GeneratedValue
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false, updatable = false)
	private User author;

	@Column(nullable = false, length = 200)
	private String title;

	@Column(columnDefinition = "text")
	private String context;

	@Column(nullable = false, length = 20)
	private QuestType type;

	@ManyToMany
	@JoinTable(name = "quest_areas", joinColumns = @JoinColumn(name = "quest_id"),
			inverseJoinColumns = @JoinColumn(name = "area_slug"))
	private Set<Area> areas = new HashSet<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private UUID imageId;

	@Column(length = 300)
	private String imageAlt;

	@Formula("(SELECT m.review_status = 'pending' FROM media m WHERE m.id = image_id)")
	private Boolean imageReviewing;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "video_id")
	private Video video;

	private Instant editedAt;

	private Instant hiddenAt;

	private Instant deletedAt;

	protected Quest() {
	}

	public Quest(User author, String title, String context, QuestType type, Set<Area> areas, UUID imageId,
			String imageAlt, Video video, Instant createdAt) {
		this.video = video;
		this.author = author;
		this.title = title;
		this.context = context;
		this.type = type;
		this.imageId = imageId;
		this.imageAlt = imageId == null ? null : imageAlt;
		this.areas.addAll(areas);
		this.createdAt = createdAt;
	}

	public boolean isWrittenBy(UUID userId) {
		return author.getId().equals(userId);
	}

	boolean edit(String title, String context, QuestType type, Set<Area> areas, UUID imageId, String imageAlt,
			Video video, Instant now) {
		String alt = imageId == null ? null : imageAlt;
		boolean changed = !Objects.equals(this.title, title) || !Objects.equals(this.context, context)
				|| this.type != type || !slugsOf(this.areas).equals(slugsOf(areas))
				|| !Objects.equals(this.imageId, imageId) || !Objects.equals(this.imageAlt, alt)
				|| !Objects.equals(getVideoId(), video == null ? null : video.getId());
		if (changed) {
			this.title = title;
			this.context = context;
			this.type = type;
			this.imageId = imageId;
			this.imageAlt = alt;
			this.video = video;
			this.areas.clear();
			this.areas.addAll(areas);
			this.editedAt = now;
		}
		return changed;
	}

	private static Set<String> slugsOf(Set<Area> areas) {
		return areas.stream().map(Area::getSlug).collect(Collectors.toSet());
	}

	void delete(Instant now) {
		this.deletedAt = now;
	}

	public boolean isRemovedByModeration() {
		return hiddenAt != null && deletedAt == null;
	}

	public UUID getId() {
		return id;
	}

	public User getAuthor() {
		return author;
	}

	public String getTitle() {
		return title;
	}

	public String getContext() {
		return context;
	}

	public QuestType getType() {
		return type;
	}

	public Set<Area> getAreas() {
		return areas;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public UUID getImageId() {
		return imageId;
	}

	public Video getVideo() {
		return video;
	}

	public UUID getVideoId() {
		return video == null ? null : video.getId();
	}

	public String getImageAlt() {
		return imageAlt;
	}

	public Instant getEditedAt() {
		return editedAt;
	}

	public boolean isImageReviewing() {
		return Boolean.TRUE.equals(imageReviewing);
	}

}
