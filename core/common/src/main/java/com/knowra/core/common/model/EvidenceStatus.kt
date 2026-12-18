package com.knowra.core.common.model

/**
 * Strict 5-tier evidence verification status according to scientific research standards.
 * Never upgrade status without verifiable source provenance and corroboration.
 */
enum class EvidenceStatus {
    UNVERIFIED,
    PARTIALLY_SUPPORTED,
    SUPPORTED,
    CONFLICTING,
    INSUFFICIENT_EVIDENCE
}
