package com.questiverso.quest;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "areas")
public class Area {

	@Id
	@Column(length = 40)
	private String slug;

	@Column(nullable = false, length = 60)
	private String name;

	protected Area() {
	}

	public String getSlug() {
		return slug;
	}

	public String getName() {
		return name;
	}

}
