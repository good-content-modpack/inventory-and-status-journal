package com.bettercontent.betterjournalinventory;

/** Metadata-only lifecycle invalidation of Forge's replacement item views. */
public interface PortableCapabilityBridge {
    void journalRefreshItemCapability();
    void journalInvalidateItemCapability();
}
