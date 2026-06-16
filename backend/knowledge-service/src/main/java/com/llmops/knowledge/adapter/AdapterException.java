package com.llmops.knowledge.adapter;

/**
 * 适配器异常
 */
public class AdapterException extends Exception {

    private final String adapterId;
    private final String adapterType;

    public AdapterException(String message) {
        super(message);
        this.adapterId = null;
        this.adapterType = null;
    }

    public AdapterException(String message, Throwable cause) {
        super(message, cause);
        this.adapterId = null;
        this.adapterType = null;
    }

    public AdapterException(String adapterId, String adapterType, String message) {
        super(message);
        this.adapterId = adapterId;
        this.adapterType = adapterType;
    }

    public AdapterException(String adapterId, String adapterType, String message, Throwable cause) {
        super(message, cause);
        this.adapterId = adapterId;
        this.adapterType = adapterType;
    }

    public String getAdapterId() {
        return adapterId;
    }

    public String getAdapterType() {
        return adapterType;
    }

    @Override
    public String toString() {
        String s = getClass().getName();
        String message = getLocalizedMessage();
        String adapterInfo = adapterId != null ? 
                String.format("[adapterId=%s, type=%s] ", adapterId, adapterType) : "";
        return (message != null) ? (s + ": " + adapterInfo + message) : s;
    }
}
