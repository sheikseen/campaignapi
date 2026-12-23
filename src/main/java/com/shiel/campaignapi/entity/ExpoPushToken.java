package com.shiel.campaignapi.entity;

import jakarta.persistence.*;

import java.io.Serializable;

@Table(name = "push_tokens")
@Entity
public class ExpoPushToken  implements Serializable{
	private static final long serialVersionUID = 1L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "pushtockenid", nullable = false)
	private Long id;

	@Column(name = "pushtocken",nullable = false, unique = true)
	private String pushToken;

	@Column(name="userid",nullable = false)
	private String userId;

	/** The Expo project of the app that saved this token. Null for apps from before the project was sent. */
	@Column(name = "projectid")
	private String projectId;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	

	public String getPushToken() {
		return pushToken;
	}

	public void setPushToken(String pushToken) {
		this.pushToken = pushToken;
	}

	
	public String getUserId() {
		return userId;
	}

	public void setUserId(String userId) {
		this.userId = userId;
	}

	public String getProjectId() {
		return projectId;
	}

	public void setProjectId(String projectId) {
		this.projectId = projectId;
	}
	
	
	
}