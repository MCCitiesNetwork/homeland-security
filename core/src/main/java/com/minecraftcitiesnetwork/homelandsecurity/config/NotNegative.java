package com.minecraftcitiesnetwork.homelandsecurity.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A number setting that may not be below zero. The loader refuses a negative value as it refuses
 * one of the wrong type: that one key takes the shipped value, with a warning naming the key, what
 * was written and the shipped value in use. A negative is a mistake, never a switch, so it is not
 * read as zero, which a setting such as {@code max-jail-time-hours} reads as "no limit".
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.RECORD_COMPONENT, ElementType.FIELD})
public @interface NotNegative {
}
