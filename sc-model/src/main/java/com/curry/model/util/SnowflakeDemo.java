package com.curry.model.util;

public class SnowflakeDemo {

    private static final long EPOCH = 1704038400000L; // 2024-01-01 00:00:00
    private static final long WORKER_BITS = 5L;
    private static final long DATACENTER_BITS = 5L;
    private static final long SEQUENCE_BITS = 12L;
    private static final long MAX_WORKER_ID = ~(-1L << WORKER_BITS);          // 31
    private static final long MAX_DATACENTER_ID = ~(-1L << DATACENTER_BITS);  // 31
    private static final long SEQUENCE_MASK = ~(-1L << SEQUENCE_BITS);        // 4095
    private static final long WORKER_SHIFT = SEQUENCE_BITS;                   // 12
    private static final long DATACENTER_SHIFT = SEQUENCE_BITS + WORKER_BITS; // 17
    private static final long TIMESTAMP_SHIFT = DATACENTER_SHIFT + DATACENTER_BITS; // 22

    private final long workerId;
    private final long datacenterId;
    private long sequence = 0L;
    private long lastTimestamp = -1L;

    public SnowflakeDemo(long workerId, long datacenterId) {
        if (workerId > MAX_WORKER_ID || workerId < 0) {
            throw new IllegalArgumentException("workerId 超出范围: 0~" + MAX_WORKER_ID);
        }
        if (datacenterId > MAX_DATACENTER_ID || datacenterId < 0) {
            throw new IllegalArgumentException("datacenterId 超出范围: 0~" + MAX_DATACENTER_ID);
        }
        this.workerId = workerId;
        this.datacenterId = datacenterId;
    }

    public synchronized long nextId() {
        long timestamp = System.currentTimeMillis();

        // 时钟回拨检查
        if (timestamp < lastTimestamp) {
            throw new IllegalStateException("时钟回拨 " + (lastTimestamp - timestamp) + "ms，拒绝生成ID");
        }

        if (timestamp == lastTimestamp) {
            // 同一毫秒内序列号自增
            sequence = (sequence + 1) & SEQUENCE_MASK;
            if (sequence == 0) {
                // 本毫秒 4096 个用完，等到下一毫秒
                timestamp = waitNextMillis(lastTimestamp);
            }
        } else {
            sequence = 0L;
        }

        lastTimestamp = timestamp;

        // 各段左移到对应位置后按位或拼接
        return ((timestamp - EPOCH) << TIMESTAMP_SHIFT)
                | (datacenterId << DATACENTER_SHIFT)
                | (workerId << WORKER_SHIFT)
                | sequence;
    }

    private long waitNextMillis(long lastTimestamp) {
        long timestamp = System.currentTimeMillis();
        while (timestamp <= lastTimestamp) {
            timestamp = System.currentTimeMillis();
        }
        return timestamp;
    }

    public static void main(String[] args) {
        SnowflakeDemo snowflake = new SnowflakeDemo(1, 1);
        for (int i = 0; i < 5; i++) {
            long id = snowflake.nextId();
            System.out.println(id + " -> 二进制: " + String.format("%64s", Long.toBinaryString(id)).replace(' ', '0'));
        }

        // 解码验证
        long id = snowflake.nextId();
        System.out.println("\n解码 ID: " + id);
        System.out.println("时间戳: " + (EPOCH + (id >> TIMESTAMP_SHIFT)));
        System.out.println("数据中心: " + ((id >> DATACENTER_SHIFT) & MAX_DATACENTER_ID));
        System.out.println("机器ID: " + ((id >> WORKER_SHIFT) & MAX_WORKER_ID));
        System.out.println("序列号: " + (id & SEQUENCE_MASK));
    }
}
