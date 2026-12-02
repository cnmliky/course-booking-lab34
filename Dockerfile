FROM eclipse-temurin:17-jdk
WORKDIR /app
COPY CourseBooking.java opengauss-jdbc-5.0.0.jar ./
RUN javac -encoding UTF-8 CourseBooking.java
ENV APP_HOST=0.0.0.0 APP_PORT=8080
EXPOSE 8080
USER 10001:10001
ENTRYPOINT ["java", "-cp", ".:opengauss-jdbc-5.0.0.jar", "CourseBooking"]
