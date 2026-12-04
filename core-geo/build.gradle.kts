import java.time.Duration

plugins {
    alias(libs.plugins.jetbrains.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(libs.junit)
}

// 单个用例挂住时必须失败并留下名字，而不是把整个 CI job 拖到 GitHub 的 6 小时上限。
// 背景：3.3.0 包名迁移后 Gradle 缓存全部失效，core-geo 测试第一次真正执行，
// 结果卡在 :core-geo:test 上 20 分钟无输出（run #55/#56），日志里看不到是谁。
// 加上 timeout 后超时会抛 "Timeout waiting to lock" 类异常，配合下面的
// started 事件即可直接从日志定位到具体用例。
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    timeout.set(Duration.ofMinutes(3))
    testLogging {
        events("started", "failed", "skipped")
        showExceptions = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
