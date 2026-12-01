package com.mujinjigi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 0단계 · Spring Boot 프로젝트 생성
 * 2단계 · 09 (@ConfigurationProperties 클래스를 찾아 등록)
 * 서버를 켜는 시작 클래스. main()을 실행하면 Spring이 뜨고 8080 포트로 요청을 받음
 * 예: .\gradlew.bat bootRun → 이 클래스의 main()이 실행됨
 */
@SpringBootApplication
// 이 패키지 아래의 @ConfigurationProperties 클래스(ShelfProperties)를 찾아 설정값을 채워 등록함
@ConfigurationPropertiesScan
public class MujinjigiApplication {

	public static void main(String[] args) {
		SpringApplication.run(MujinjigiApplication.class, args);
	}

}
