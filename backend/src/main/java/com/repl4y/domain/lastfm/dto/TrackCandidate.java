package com.repl4y.domain.lastfm.dto;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

@Getter
@ToString
@EqualsAndHashCode
public class TrackCandidate {

    private final String artist;
    private final String title;
    private final String sourceTag;

    public TrackCandidate(
            String artist,
            String title,
            String sourceTag
    ) {
        this.artist = artist;
        this.title = title;
        this.sourceTag = sourceTag;
    }

    public String displayName() {
        return artist + " - " + title;
    }
}
