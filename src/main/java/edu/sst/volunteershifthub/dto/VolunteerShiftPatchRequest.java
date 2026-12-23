package edu.sst.volunteershifthub.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Omitted fields are preserved. Explicit null is rejected for every field. Empty causeTags [] clears tags. */
public class VolunteerShiftPatchRequest {
    @TrimmedSize(min = 2, max = 100)
    private String title;
    @TrimmedSize(min = 5, max = 1000)
    private String description;
    @Size(max = 10)
    private List<@NotBlank @TrimmedSize(min = 1, max = 40) String> causeTags;
    @Positive
    private Long ownerId;

    private boolean titlePresent;
    private boolean descriptionPresent;
    private boolean causeTagsPresent;
    private boolean ownerIdPresent;

    public String getTitle() { return title; }
    @JsonSetter(nulls = Nulls.FAIL)
    public void setTitle(String value) {
        title = value;
        titlePresent = true;
    }

    public String getDescription() { return description; }
    @JsonSetter(nulls = Nulls.FAIL)
    public void setDescription(String value) {
        description = value;
        descriptionPresent = true;
    }

    public List<String> getCauseTags() { return causeTags; }
    @JsonSetter(nulls = Nulls.FAIL)
    public void setCauseTags(List<String> value) {
        causeTags = value;
        causeTagsPresent = true;
    }

    public Long getOwnerId() { return ownerId; }
    @JsonSetter(nulls = Nulls.FAIL)
    public void setOwnerId(Long value) {
        ownerId = value;
        ownerIdPresent = true;
    }

    public boolean hasTitle() { return titlePresent; }
    public boolean hasDescription() { return descriptionPresent; }
    public boolean hasCauseTags() { return causeTagsPresent; }
    public boolean hasOwnerId() { return ownerIdPresent; }
}
