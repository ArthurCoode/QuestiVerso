package com.questiverso.contribution;

import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "sources")
public class Source {

	@Id
	@GeneratedValue
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "contribution_id", nullable = false, updatable = false)
	private Contribution contribution;

	@Column(nullable = false, length = 2048)
	private String url;

	@Column(length = 300)
	private String title;

	protected Source() {
	}

	Source(Contribution contribution, String url, String title) {
		this.contribution = contribution;
		this.url = url;
		this.title = title;
	}

	public String getUrl() {
		return url;
	}

	public String getTitle() {
		return title;
	}

	Draft toDraft() {
		return new Draft(url, title);
	}

	record Draft(String url, String title) {
	}

}
