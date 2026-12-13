# Builds the backend into a container image.
#
#   docker build -t piggybank-backend .
#   docker run -p 8080:8080 --env-file .env piggybank-backend
#
# Two stages. The first has the full Java Development Kit and builds the jar with the project's
# Maven wrapper, so it uses the same Maven version as laptops and CI. The second has only the Java
# runtime and the jar, so the image that is shipped is small and contains no source code.

FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn ./.mvn
COPY src ./src
# Tests are skipped here because CI has already run them.
RUN chmod +x mvnw && ./mvnw -B -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app
# Run as an ordinary user, not root.
RUN useradd --system piggybank
USER piggybank
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
# Use up to three quarters of the container's memory for Java.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
