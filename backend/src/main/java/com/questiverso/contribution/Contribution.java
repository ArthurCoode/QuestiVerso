package com.questiverso.contribution;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.questiverso.quest.DepthLevel;
import com.questiverso.quest.Quest;
import com.questiverso.user.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "contributions")
public class Contribution {

	@Id
	@GeneratedValue
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "quest_id", nullable = false, updatable = false)
	private Quest quest;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false, updatable = false)
	private User author;

	@Column(nullable = false, length = 10)
	private DepthLevel depthLevel;

	@Column(nullable = false, length = 15)
	private Angle angle;

	@Column(nullable = false, columnDefinition = "text")
	private String body;

	@Column(nullable = false, insertable = false, updatable = false)
	private int thinkCount;

	@OneToMany(mappedBy = "contribution", cascade = CascadeType.PERSIST, orphanRemoval = true)
	@OrderBy("id")
	private List<Source> sources = new ArrayList<>();

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	private Instant editedAt;

	private Instant hiddenAt;

	private Instant deletedAt;

	protected Contribution() {
	}

	public Contribution(Quest quest, User author, DepthLevel depthLevel, Angle angle, String body,
			Instant createdAt) {
		this.quest = quest;
		this.author = author;
		this.depthLevel = depthLevel;
		this.angle = angle;
		this.body = body;
		this.createdAt = createdAt;
	}

	public void addSource(String url, String title) {
		sources.add(new Source(this, url, title));
	}

	boolean edit(Angle angle, String body, List<Source.Draft> drafts, Instant now) {
		boolean changed = this.angle != angle || !Objects.equals(this.body, body)
				|| !sources.stream().map(Source::toDraft).toList().equals(drafts);
		if (changed) {
			this.angle = angle;
			this.body = body;
			this.sources.clear();
			drafts.forEach(draft -> addSource(draft.url(), draft.title()));
			this.editedAt = now;
		}
		return changed;
	}

	void delete(Instant now) {
		this.deletedAt = now;
	}

	public Quest getQuest() {
		return quest;
	}

	public boolean isWrittenBy(UUID userId) {
		return author.getId().equals(userId);
	}

	public UUID getId() {
		return id;
	}

	public User getAuthor() {
		return author;
	}

	public DepthLevel getDepthLevel() {
		return depthLevel;
	}

	public Angle getAngle() {
		return angle;
	}

	public String getBody() {
		return body;
	}

	public int getThinkCount() {
		return thinkCount;
	}

	public List<Source> getSources() {
		return sources;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getEditedAt() {
		return editedAt;
	}

}
