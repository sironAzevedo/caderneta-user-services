FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

RUN test -r /usr/share/zoneinfo/America/Sao_Paulo \
    && ln -snf /usr/share/zoneinfo/America/Sao_Paulo /etc/localtime \
    && echo "America/Sao_Paulo" > /etc/timezone

ENV TZ=America/Sao_Paulo
ENV LANG=C.UTF-8

ARG JAR_FILE=target/*.jar
COPY ${JAR_FILE} app.jar

ENTRYPOINT ["java", "-Duser.timezone=America/Sao_Paulo", "-jar", "/app/app.jar"]
