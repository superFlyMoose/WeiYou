package com.weiyou.mall.common;
import com.weiyou.mall.module.goods.service.GoodsService;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 基于 Redisson 的分布式锁工具。
 *
 * 用于缓存击穿时单线程回源和秒杀扣库存的跨进程互斥。
 * 锁的 lease 到期前看门狗会续期，业务没跑完不会提前释放。
 */
@Component
public class DistributedLock {

    @Autowired
    private RedissonClient redissonClient;

    /**
     * 尝试获取锁。
     *
     * @param key          业务 key，内部统一加 weiyou:lock: 前缀
     * @param waitSeconds  最多等待多久
     * @param leaseSeconds 锁自动释放时间，业务未完成时看门狗会续期
     */
    public boolean tryLock(String key, long waitSeconds, long leaseSeconds) throws InterruptedException {
        RLock lock = redissonClient.getLock("weiyou:lock:" + key);
        return lock.tryLock(waitSeconds, leaseSeconds, TimeUnit.SECONDS);
    }

    /** 释放锁，只释放当前线程持有的锁 */
    public void unlock(String key) {
        RLock lock = redissonClient.getLock("weiyou:lock:" + key);
        // 只有持有锁的线程能释放，防止误删别人的锁
        if (lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }
}
