# JRE 17 (Eclipse Temurin). Image openjdk cũ đã bị gỡ khỏi Docker Hub
FROM eclipse-temurin:17-jre-alpine

# Sao chép tệp JAR của ứng dụng vào container
COPY target/mebe-0.0.1-SNAPSHOT.jar mebe-0.0.1-SNAPSHOT.jar

# Mở cổng 8080 để truy cập ứng dụng
EXPOSE 8080

# Docker tự biết app sống hay chết
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -q -O /dev/null http://localhost:8080/actuator/health || exit 1

# Biến môi trường (DB_URL, DB_PASSWORD, REDIS_HOST, JWT_SECRET, ...) được truyền lúc chạy,
# xem BE/Project_MeBe/.env.example và docker/docker-compose.yml

# Chạy ứng dụng Spring Boot
ENTRYPOINT ["java", "-jar", "/mebe-0.0.1-SNAPSHOT.jar"]
