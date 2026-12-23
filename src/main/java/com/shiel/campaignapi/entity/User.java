
package com.shiel.campaignapi.entity;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Date;
import java.util.List;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.*;

@Table(name = "user")
@Entity
public class User implements UserDetails {
	private static final long serialVersionUID = 8591589972911374544L;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "userid", nullable = false)
	private Integer userId;

	@Column(name = "fullname", nullable = false)
	private String fullName;

	@Column(unique = true, length = 100, nullable = false)
	private String email;

	@Column(nullable = false)
	private String password;

	@Column(nullable = false)
	private String place;

	@Column(nullable = false)
	private String phone;

	@Column(nullable = false)
	private int age;

	@Column(nullable = false)
	private String gender;

	@Column(name = "status", nullable = true)
	private UserStatus status;

	/** Set by staff for someone who came to camps before the app was used. */
	@JsonIgnore
	@Column(name = "camebefore")
	private Boolean cameBefore;

	@JsonIgnore
	public boolean isCameBefore() {
		return Boolean.TRUE.equals(cameBefore);
	}

	@JsonIgnore
	public void setCameBefore(boolean cameBefore) {
		this.cameBefore = cameBefore;
	}

	@CreationTimestamp
	@Column(updatable = false, name = "createdat")
	private Date createdAt;

	@UpdateTimestamp
	@Column(name = "updatedat")
	private Date updatedAt;

	@Column
	private LocalDateTime deletedAt;

	@ManyToOne
	@JoinColumn(name = "countryId", referencedColumnName = "countryId", nullable = true)
	private Country countryId;

	@ManyToMany(fetch = FetchType.EAGER)
	@JoinTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"), inverseJoinColumns = @JoinColumn(name = "role_id"))
	private List<Role> roles;

	public User() {
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of();
	}

	@JsonIgnore
	public String getPassword() {
		return password;
	}

	@Override
	public String getUsername() {
		return email;
	}

	@Override
	public boolean isAccountNonExpired() {
		return true;
	}

	@Override
	public boolean isAccountNonLocked() {
		return true;
	}

	@Override
	public boolean isCredentialsNonExpired() {
		return true;
	}

	public String getFullName() {
		return fullName;
	}

	public User setFullName(String fullName) {
		this.fullName = fullName;
		return this;
	}

	public String getEmail() {
		return email;
	}

	public User setEmail(String email) {
		this.email = email;
		return this;
	}

	public User setPassword(String password) {
		this.password = password;
		return this;
	}

	public Date getCreatedAt() {
		return createdAt;
	}

	public User setCreatedAt(Date createdAt) {
		this.createdAt = createdAt;
		return this;
	}

	public Date getUpdatedAt() {
		return updatedAt;
	}

	public User setUpdatedAt(Date updatedAt) {
		this.updatedAt = updatedAt;
		return this;
	}

	public LocalDateTime getDeletedAt() {
		return deletedAt;
	}

	public User setDeletedAt(LocalDateTime deletedAt) {
		this.deletedAt = deletedAt;
		return this;
	}

	public Integer getUserId() {
		return userId;
	}

	public void setUserId(Integer userId) {
		this.userId = userId;
	}

	public String getPlace() {
		return place;
	}

	public User setPlace(String place) {
		this.place = place;
		return this;
	}


	public String getPhone() {
		return phone;
	}

	public Country getCountryId() {
		return countryId;
	}

	public User setCountryId(Country countryId) {
		this.countryId = countryId;
		return this;
	}

	public User setPhone(String phone) {
		this.phone = phone;
		return this;
	}

	public int getAge() {
		return age;
	}

	public User setAge(int age) {
		this.age = age;
		return this;
	}

	public String getGender() {
		return gender;
	}

	public User setGender(String gender) {
		this.gender = gender;
		return this;
	}

	public List<Role> getRoles() {
		return roles;
	}

	public void setRoles(List<Role> roles) {
		this.roles = roles;
	}

	public UserStatus getStatus() {
		return status;
	}

	public User setStatus(UserStatus status) {
		this.status = status;
		return this;

	}

	@Override
	public boolean isEnabled() {
		return true;
	}

	@Override
	public String toString() {
		return "User [userId=" + userId + ", fullName=" + fullName + ", email=" + email + ", password=" + password
				+ ", place=" + place + ", countryId=" + countryId + ", phone=" + phone + ", age=" + age + ", gender="
				+ gender + ", createdAt=" + createdAt + ", updatedAt=" + updatedAt + ", deltedAt=" + deletedAt
				+ "roles=" + roles + ",status=" + status + "]";
	}

	public enum UserStatus {
		ACTIVE, DEACTIVATED
	}

}