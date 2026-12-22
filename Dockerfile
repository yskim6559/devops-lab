# 실행용 이미지: JDK가 아닌 JRE, 패치 버전까지 고정
FROM eclipse-temurin:21.0.13.1_2-jre
WORKDIR /app
# CI(또는 로컬)에서 테스트·빌드한 jar만 복사
COPY build/libs/app.jar app.jar
# root가 아닌 사용자로 실행
USER 10001:10001
EXPOSE 8088
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
