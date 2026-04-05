package com.ratelimiter.model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;

public final class RateLimitKey {
    private final EnumMap<RateLimitDimension, String> dimensions;
    private final String compositeKey;

    private RateLimitKey(Map<RateLimitDimension, String> source) {
        if (source == null || source.isEmpty()) {
            throw new IllegalArgumentException("At least one key dimension is required.");
        }

        EnumMap<RateLimitDimension, String> copy = new EnumMap<>(RateLimitDimension.class);
        for (Map.Entry<RateLimitDimension, String> entry : source.entrySet()) {
            RateLimitDimension dimension = Objects.requireNonNull(entry.getKey(), "dimension cannot be null");
            String value = Objects.requireNonNull(entry.getValue(), "dimension value cannot be null").trim();
            if (value.isEmpty()) {
                throw new IllegalArgumentException("dimension value cannot be empty");
            }
            copy.put(dimension, value);
        }

        this.dimensions = copy;
        this.compositeKey = buildCompositeKey(copy);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static RateLimitKey of(RateLimitDimension dimension, String value) {
        return builder().with(dimension, value).build();
    }

    public Map<RateLimitDimension, String> dimensions() {
        return Collections.unmodifiableMap(dimensions);
    }

    public String compositeKey() {
        return compositeKey;
    }

    private static String buildCompositeKey(EnumMap<RateLimitDimension, String> source) {
        StringJoiner joiner = new StringJoiner("|");
        for (RateLimitDimension dimension : RateLimitDimension.values()) {
            if (source.containsKey(dimension)) {
                joiner.add(dimension.name() + "=" + source.get(dimension));
            }
        }
        return joiner.toString();
    }

    @Override
    public String toString() {
        return compositeKey;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RateLimitKey that)) {
            return false;
        }
        return compositeKey.equals(that.compositeKey);
    }

    @Override
    public int hashCode() {
        return compositeKey.hashCode();
    }

    public static final class Builder {
        private final EnumMap<RateLimitDimension, String> values = new EnumMap<>(RateLimitDimension.class);

        public Builder with(RateLimitDimension dimension, String value) {
            values.put(dimension, value);
            return this;
        }

        public RateLimitKey build() {
            return new RateLimitKey(values);
        }
    }
}
