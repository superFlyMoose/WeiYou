# syntax=docker/dockerfile:1
# 后端镜像多阶段构建：构建期用 Maven + JDK17，运行期只保留 JRE，显著减小镜像体积

# ===== 第一阶段：构建 =====
FROM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /build

# 先只拷 pom，利用 Docker 层缓存：依赖没变时不会重复下载
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ===== 第二阶段：运行 =====
FROM eclipse-temurin:17-jre-noble
WORKDIR /app

# 非 root 运行，符合生产安全基线
RUN useradd -m -u 10001 app && mkdir -p /app/logs && chown -R app:app /app
COPY --from=builder /build/target/*.jar /app/app.jar

USER 10001
EXPOSE 28020

# 中间件地址全部通过环境变量注入（DB_URL / REDIS_HOST / ES_URI ...），镜像与配置解耦
ENV JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
