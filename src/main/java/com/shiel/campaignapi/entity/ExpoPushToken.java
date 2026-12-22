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
	
	
	
}