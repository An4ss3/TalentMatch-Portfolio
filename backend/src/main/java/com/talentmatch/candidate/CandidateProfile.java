package com.talentmatch.candidate;

import java.time.Instant;

import org.hibernate.annotations.UpdateTimestamp;

import com.talentmatch.common.persistence.BaseEntity;
import com.talentmatch.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** Professional profile of a candidate (1:1 with a CANDIDATE user, owned by this side). */
@Entity
@Table(name = "candidate_profiles")
public class CandidateProfile extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true, updatable = false)
    private User user;

    @Column(length = 150)
    private String headline;

    @Column(length = 2000)
    private String summary;

    /** Comma-separated list, searchable with LIKE. */
    @Column(length = 500)
    private String skills;

    @Column(name = "years_experience")
    private Integer yearsExperience;

    @Enumerated(EnumType.STRING)
    @Column(name = "education_level", length = 20)
    private EducationLevel educationLevel;

    @Column(length = 80)
    private String city;

    @Column(name = "linkedin_url", length = 255)
    private String linkedinUrl;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CandidateProfile() {
    }

    public CandidateProfile(User user) {
        this.user = user;
    }

    public User getUser() { return user; }
    public String getHeadline() { return headline; }
    public void setHeadline(String headline) { this.headline = headline; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getSkills() { return skills; }
    public void setSkills(String skills) { this.skills = skills; }
    public Integer getYearsExperience() { return yearsExperience; }
    public void setYearsExperience(Integer yearsExperience) { this.yearsExperience = yearsExperience; }
    public EducationLevel getEducationLevel() { return educationLevel; }
    public void setEducationLevel(EducationLevel educationLevel) { this.educationLevel = educationLevel; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getLinkedinUrl() { return linkedinUrl; }
    public void setLinkedinUrl(String linkedinUrl) { this.linkedinUrl = linkedinUrl; }
    public Instant getUpdatedAt() { return updatedAt; }
}
