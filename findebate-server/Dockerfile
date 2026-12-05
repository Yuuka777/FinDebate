# 构建阶段：编译并打包
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

# 运行阶段：仅带 JRE 与产物
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/findebate-server-1.0.0.jar app.jar
# 财报数据在 jar 外部，按配置 ./data/companies 读取
COPY data ./data
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
