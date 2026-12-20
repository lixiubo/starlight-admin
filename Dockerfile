# ===== 构建阶段（JDK 8 + Maven） =====
FROM maven:3.8-openjdk-8-slim AS builder

WORKDIR /build

# 先 copy pom，利用 docker 缓存依赖
COPY pom.xml .
RUN mvn dependency:go-offline -B

# copy 源码并打包
COPY src ./src
RUN mvn clean package -DskipTests -B

# ===== 运行阶段（JRE 8，alpine 体积小） =====
FROM openjdk:8-jre-alpine

# 时区：全局统一 UTC+0
RUN apk add --no-cache tzdata \
    && cp /usr/share/zoneinfo/UTC /etc/localtime \
    && echo "UTC" > /etc/timezone

WORKDIR /app

# 日志目录（容器内，挂载到宿主机）
RUN mkdir -p /data/starlight/logs

# Firebase serviceAccountKey 挂载目录（生产用 -v 挂载）
RUN mkdir -p /app/config

# 从构建阶段 copy jar
COPY --from=builder /build/target/starlight-admin.jar app.jar

EXPOSE 8080

ENV TZ=UTC
ENV JAVA_OPTS="-Xms256m -Xmx512m -Dfile.encoding=UTF-8 -Duser.timezone=UTC"
ENV SPRING_PROFILES_ACTIVE=prod
# 日志同时输出到 stdout（docker logs 可看）和 $LOG_DIR 下的滚动文件（可挂载到宿主机）
ENV LOG_DIR=/app

# exec 让 java 成为容器 1 号进程，docker stop 时能优雅停机并 flush 日志
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar --spring.profiles.active=${SPRING_PROFILES_ACTIVE:-prod}"]
