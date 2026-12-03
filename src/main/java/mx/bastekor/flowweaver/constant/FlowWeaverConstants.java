package mx.bastekor.flowweaver.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class FlowWeaverConstants {
    public static final String GROUP_CODE_PREFIX = "GC#";
    public static final String BUSINESS_LOG_PREFIX = "BL#";
    public static final String AUDIT_TRAIL_PREFIX = "AT#";
    public static final String PROCESS_STATUS = "process_status";
    public static final String METHOD_DURATION = "method_duration";
    public static final String MAPPED_DURATION = "mapped_duration";
    public static final String ORIGIN_THREAD_NAME = "origin_thread_name";
    public static final String INTERCEPTED_THREAD_NAME = "intercepted_thread_name";
}