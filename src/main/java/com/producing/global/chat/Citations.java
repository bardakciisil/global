package com.producing.global.chat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.producing.global.chat.dto.Citation;

final class Citations {

    // Matches [1] and also [1, 3].
    private static final Pattern MARKER = Pattern.compile("\\[(\\d{1,3}(?:\\s*,\\s*\\d{1,3})*)]");

    private Citations() {
    }

    /** Keeps only the sources the answer really refers to. */
    static List<Citation> usedIn(String answer, List<Citation> sources) {
        Set<Integer> used = new HashSet<>();
        Matcher matcher = MARKER.matcher(answer);
        while (matcher.find()) {
            for (String number : matcher.group(1).split(",")) {
                used.add(Integer.parseInt(number.trim()));
            }
        }
        return sources.stream().filter(s -> used.contains(s.index())).toList();
    }

}
