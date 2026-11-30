package com.spectrumsim.service.coverage;

/** Signal quality of one grid cell. */
public enum CoverageLevel {
    /** HD video, fast downloads. */
    STRONG,
    /** Calls and browsing work; video may buffer. */
    WEAK,
    /** Dead zone: no usable signal. */
    NONE
}
