package com.iflytek.astron.console.hub.aspect;

import com.iflytek.astron.console.hub.annotation.DistributedLock;
import com.iflytek.astron.console.hub.exception.DistributedLockException;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.redisson.api.RLock;
import org.redisson.api.RReadWriteLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.ParserContext;
import org.springframework.expression.common.TemplateParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

/**
 * Distributed lock aspect
 *
 * Handles @DistributedLock annotation, implements distributed lock acquisition and release logic.
 * Supports multiple lock types: reentrant lock, fair lock, read-write lock. Supports SpEL
 * expression parsing for lock key values
 *
 * @author Astron Console Team
 * @since 1.0.0
 */
@Slf4j
@Aspect
@Component
public class DistributedLockAspect {
    // 创建分布式锁对象
    /*
    哈希结构 存储锁信息，支持高并发环境下的快速访问和修改，RedissonClient是Redisson提供的核心接口，用于与Redis服务器进行交互，获取锁对象等。
    */
    private final RedissonClient redissonClient;
    // SpEL表达式解析器，用于解析分布式锁注解中定义的锁键表达式
    private final ExpressionParser parser = new SpelExpressionParser();
    // 参数名探测器，用于在解析SpEL表达式时获取方法参数名称
    private final ParameterNameDiscoverer nameDiscoverer = new DefaultParameterNameDiscoverer();

    @Autowired
    public DistributedLockAspect(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    /**
     * Distributed lock around advice
     *
     * @param point Join point ,拦截的业务方法
     * @param distributedLock Distributed lock annotation, 分布式锁注解对象，包含锁的配置参数
     * @return Method execution result
     * @throws Throwable Method execution exception
     */
    @Around("@annotation(distributedLock)")
    public Object around(ProceedingJoinPoint point, DistributedLock distributedLock) throws Throwable {
        String lockKey = parseLockKey(distributedLock.key(), point);
        RLock lock = getLock(lockKey, distributedLock.lockType());

        if (distributedLock.enableLog()) {
            logLockOperation(lockKey, distributedLock, "attempting to acquire");
        }

        return executeLockLogic(point, distributedLock, lockKey, lock);
    }

    /**
     * Main method for executing lock logic
     */
    private Object executeLockLogic(ProceedingJoinPoint point, DistributedLock distributedLock, String lockKey, RLock lock) throws Throwable {
        boolean acquired = false;
        long startTime = System.currentTimeMillis();

        try {
            //尝试加锁
            acquired = tryLock(lock, distributedLock);
            //如果没有抢到锁，根据注解配置的失败策略进行处理
            if (!acquired) {
                return handleLockFailure(lockKey, distributedLock, point);
            }
            //成功抢到锁，记录日志
            logSuccessfulAcquisition(distributedLock, lockKey, startTime);
            //执行业务逻辑
            return point.proceed();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw createLockException(lockKey, distributedLock, e);
        } catch (Exception e) {
            log.error("Distributed lock execution exception: key={}, message={}", lockKey, e.getMessage(), e);
            throw e;
        } finally {
            //安全退出，释放锁，防止死锁
            releaseLockSafely(distributedLock, lockKey, lock, acquired, startTime);
        }
    }

    /**
     * Log successful lock acquisition
     * 日志记录
     */
    private void logSuccessfulAcquisition(DistributedLock distributedLock, String lockKey, long startTime) {
        if (distributedLock.enableLog()) {
            long acquireTime = System.currentTimeMillis() - startTime;
            log.info("Successfully acquired distributed lock: key={}, description={}, acquireTime={}ms", lockKey, distributedLock.description(), acquireTime);
        }
    }

    /**
     * Create lock exception
     */
    private DistributedLockException createLockException(String lockKey, DistributedLock distributedLock, InterruptedException e) {
        return new DistributedLockException(lockKey, DistributedLockException.LockErrorType.ACQUIRE_TIMEOUT, "Thread interrupted while acquiring lock", e);
    }

    /**
     * Release lock safely
     */
    private void releaseLockSafely(DistributedLock distributedLock, String lockKey, RLock lock, boolean acquired, long startTime) {
        if (acquired && lock.isHeldByCurrentThread()) {
            try {
                lock.unlock();
                if (distributedLock.enableLog()) {
                    long totalTime = System.currentTimeMillis() - startTime;
                    log.info("Successfully released distributed lock: key={}, totalTime={}ms", lockKey, totalTime);
                }
            } catch (Exception e) {
                log.error("Failed to release distributed lock: key={}, message={}", lockKey, e.getMessage(), e);
                throw new DistributedLockException(lockKey, DistributedLockException.LockErrorType.RELEASE_FAILED, "Lock release failed: " + e.getMessage(), e);
            }
        }
    }

    /**
     * Parse lock key, supports SpEL expressions
     * 动态Key解析，支持SpEL表达式，将注解中定义的key表达式转化为字符串。
     */
    private String parseLockKey(String keyExpression, ProceedingJoinPoint point) {
        try {
            if (!keyExpression.contains("#{")) {
                return keyExpression;
            }

            MethodSignature signature = (MethodSignature) point.getSignature();
            Method method = signature.getMethod();
            Object[] args = point.getArgs();

            EvaluationContext context = new MethodBasedEvaluationContext(point.getTarget(), method, args, nameDiscoverer);

            ParserContext parserContext = new TemplateParserContext();
            Expression expression = parser.parseExpression(keyExpression, parserContext);
            Object result = expression.getValue(context);

            return result != null ? result.toString() : keyExpression;
        } catch (Exception e) {
            log.error("Failed to parse lock key: keyExpression={}, error={}", keyExpression, e.getMessage(), e);
            throw new DistributedLockException(keyExpression, DistributedLockException.LockErrorType.KEY_PARSE_FAILED, "Lock key parsing failed: " + e.getMessage(), e);
        }
    }

    /**
     * Get corresponding lock object based on lock type
     * 根据apiKey, 去redis仓库获取锁对象
     */
    private RLock getLock(String lockKey, DistributedLock.LockType lockType) {
        try {
            return switch (lockType) {
                case REENTRANT -> redissonClient.getLock(lockKey);
                case FAIR -> redissonClient.getFairLock(lockKey);
                case READ -> {
                    RReadWriteLock readWriteLock = redissonClient.getReadWriteLock(lockKey);
                    yield readWriteLock.readLock();
                }
                case WRITE -> {
                    RReadWriteLock readWriteLock = redissonClient.getReadWriteLock(lockKey);
                    yield readWriteLock.writeLock();
                }
            };
        } catch (Exception e) {
            log.error("Failed to get lock object: key={}, lockType={}, error={}", lockKey, lockType, e.getMessage(), e);
            throw new DistributedLockException(lockKey,
                DistributedLockException.LockErrorType.REDIS_CONNECTION_ERROR,
                "Failed to get lock object: " + e.getMessage(), e);
        }
    }

    /**
     * Try to acquire lock
     */
    private boolean tryLock(RLock lock, DistributedLock distributedLock) throws InterruptedException {
        //不等待，立即尝试获取锁
        if (distributedLock.waitTime() <= 0) {
            //有设置leasetime，锁在leaseTime时间后自动释放
            if (distributedLock.leaseTime() > 0) {
                return lock.tryLock(0, distributedLock.leaseTime(), distributedLock.timeUnit());
            }
            //没有设置leaseTime，锁不会自动释放，Redisson启动看门狗机制，只要业务没执行完，自动续期
            else {
                return lock.tryLock();
            }
        }
        //超时等待尝试
        else {
            // Wait for specified time to acquire lock
            if (distributedLock.leaseTime() > 0) {
                return lock.tryLock(distributedLock.waitTime(), distributedLock.leaseTime(), distributedLock.timeUnit());
            } else {
                return lock.tryLock(distributedLock.waitTime(), distributedLock.timeUnit());
            }
        }
    }

    /**
     * Handle lock acquisition failure
     */
    private Object handleLockFailure(String lockKey, DistributedLock distributedLock,
            ProceedingJoinPoint point) throws Throwable {
        logLockFailure(lockKey, distributedLock);
        return executeFailureStrategy(lockKey, distributedLock, point);
    }

    private void logLockFailure(String lockKey, DistributedLock distributedLock) {
        String message = String.format("Failed to acquire distributed lock: key=%s, waitTime=%d%s",
                lockKey, distributedLock.waitTime(), distributedLock.timeUnit().name().toLowerCase());
        log.warn(message);
    }

    private Object executeFailureStrategy(String lockKey, DistributedLock distributedLock,
                                        ProceedingJoinPoint point) throws Throwable {
        return switch (distributedLock.failStrategy()) {
            case EXCEPTION -> throw new DistributedLockException(lockKey,
                DistributedLockException.LockErrorType.ACQUIRE_TIMEOUT,
                "Distributed lock acquisition timeout");
            case RETURN_NULL -> null;
            case CONTINUE -> {
                log.warn("Distributed lock acquisition failed, but continuing business logic execution: key={}", lockKey);
                yield point.proceed();
            }
        };
    }

    /**
     * Log lock operation
     */
    private void logLockOperation(String lockKey, DistributedLock distributedLock, String operation) {
        log.info("Distributed lock operation: operation={}, key={}, lockType={}, waitTime={}s, leaseTime={}s, " + "failStrategy={}, description={}", operation, lockKey, distributedLock.lockType(),
                getTimeInSeconds(distributedLock.waitTime(), distributedLock.timeUnit()), getTimeInSeconds(distributedLock.leaseTime(), distributedLock.timeUnit()), distributedLock.failStrategy(), distributedLock.description());
    }

    /**
     * Convert time to seconds
     */
    private long getTimeInSeconds(long time, TimeUnit timeUnit) {
        return timeUnit.toSeconds(time);
    }
}
