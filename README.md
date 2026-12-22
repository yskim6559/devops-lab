# devops-lab — 변경 한 건을 운영까지 보내고 되돌리기

오늘 강의의 시연은 모두 이 프로젝트 하나로 진행합니다. 강사가 화면에서 시연하고, **따라 하고 싶은 분은 이 순서대로 같이 하시면 됩니다**(보기만 해도 괜찮습니다). AWS(5단계)와 Jenkins(6단계)는 본인 AWS 계정이 있을 때만 따라 하세요. 과금이 생길 수 있습니다.
`/version` 응답을 **v1 → v2**로 바꾸는 변경 한 건이 PR → CI → 이미지 → EC2 배포 → 장애 → 롤백까지 가는 과정을 따라갑니다.

| 엔드포인트 | 기본 응답 | 비고 |
|---|---|---|
| `GET /version` | `v1` | `App.java`의 `VERSION` 값 |
| `GET /health` | `200 UP` | 환경 변수 `LAB_READY=false`이면 `503 NOT READY` |

앱 포트는 **8088**입니다(Jenkins가 8080을 쓰므로 분리).

## 0. 준비 (2026-12 기준)

| 도구 | 버전 |
|---|---|
| Git (Windows) | 2.56.1.windows.2 |
| Docker Desktop | 4.102.0 (최신 패치) |
| JDK | Temurin 21 (21.0.13.1) |
| Gradle | 설치하지 않아도 됩니다 — `gradlew`(Wrapper)가 9.9.4를 받아 체크섬까지 검증합니다 |

```powershell
git --version
docker version
java -version
.\gradlew.bat --version      # macOS·Linux: ./gradlew --version
```

> Windows PowerShell에서는 `curl` 대신 `curl.exe`를 쓰세요.

## 1. Git — 기준선과 변경 한 건 (2챕터)

```powershell
git init -b main
git add .
git commit -m "chore: v1 기준선"
git update-index --chmod=+x gradlew        # Linux 러너에서 실행 권한 유지
git commit -m "chore: gradlew 실행 권한"
```

GitHub에 **빈 저장소**를 만들고 연결합니다.

```powershell
git remote add origin https://github.com/<계정>/devops-lab.git
git push -u origin main
```

브랜치를 만들고 `src/main/java/lab/App.java`의 `VERSION`만 `"v2"`로 바꿉니다. **테스트 기대값은 아직 v1으로 둡니다.**

```powershell
git switch -c feature/version
git diff
git add src/main/java/lab/App.java
git commit -m "feat: API 버전을 v2로 변경"
git push -u origin feature/version
```

GitHub에서 PR을 엽니다. 커밋 SHA와 변경 한 줄을 기록해 두세요.

## 2. Docker — main의 v1을 먼저 실행 (3챕터)

```powershell
git switch main
.\gradlew.bat clean test bootJar
docker build -t devops-lab:v1 .
docker run -d --name devops-lab-v1 -p 127.0.0.1:8088:8088 devops-lab:v1
curl.exe -i http://localhost:8088/version      # 200, v1
docker ps
docker logs devops-lab-v1
```

이 v1 컨테이너는 **지우지 마세요.** 7단계 복구 실습에서 다시 씁니다.

`-p 127.0.0.1:8088:8088`은 내 PC에서만 접속되게 묶는 설정입니다. 같은 와이파이의 다른 기기에 실습 앱이 노출되지 않습니다.

## 3. AWS — EC2 준비 (4챕터)

슬라이드 순서대로 EC2 생성 → 보안 그룹(22, 8088 / Jenkins를 쓰면 8080은 내 IP + GitHub hooks IP만) → SSH 접속까지 진행합니다.

## 4. CI — 빨간불에서 초록불까지 (5챕터)

1. `feature/version` PR에서 `CI / test`가 **실패**하는지 확인합니다. 로그에서 `expected: <v1> but was: <v2>`를 찾으세요.
2. 로컬에서 같은 실패를 재현합니다: `.\gradlew.bat test`
3. `src/test/java/lab/AppTest.java`의 기대값을 `"v2"`로 고칩니다.

```powershell
.\gradlew.bat test
git add src/test/java/lab/AppTest.java
git commit -m "test: 버전 계약을 v2로 갱신"
git push
```

4. PR에서 초록불을 확인하고 merge합니다. (Settings → Branches에서 `CI / test`를 필수 검사로 지정하면 빨간불일 때 merge 버튼이 잠깁니다.)

## 5. 배포 — v2를 EC2로 (6챕터)

슬라이드의 ECR 저장소(`devops-lab`, 태그 불변) · OIDC 역할 · EC2 IAM Role 설정을 마친 뒤 저장소에 다음을 등록합니다.

| 종류 | 이름 | 값 |
|---|---|---|
| Secret | `AWS_ROLE_ARN` | OIDC로 맡을 역할 ARN (`devops-lab` 저장소에 대한 push 권한 + `ecr:DescribeImages`) |
| Secret | `EC2_HOST` / `EC2_USERNAME` / `EC2_PRIVATE_KEY` | EC2 주소 / `ubuntu` / .pem 내용 |
| Variable | `DEPLOY_ENABLED` | `true` (이 값이 있어야 `deploy.yml`이 실행됩니다) |

Actions 탭에서 **Deploy To EC2**를 실행(또는 main에 push)하고 `http://<EC2 IP>:8088/version`에서 `v2`를 확인합니다.
롤백은 이전 커밋의 실행을 **Re-run all jobs** 하면 그 SHA 이미지가 다시 배포됩니다. ECR 태그가 불변이라 같은 SHA로 다시 push할 수 없으므로, deploy.yml은 이미 있는 이미지를 재사용하도록 되어 있습니다.

## 6. Jenkins — 같은 흐름을 다른 도구로 (7챕터)

EC2에 Jenkins(LTS 2.580.3)를 설치하고, Pipeline script from SCM → 이 저장소 → Script Path `Jenkinsfile`을 지정합니다. 같은 8088 포트의 `devops-lab` 컨테이너를 교체합니다.

## 7. 장애와 복구 — 503을 보고 v1으로 (8챕터)

로컬에서 v2 이미지를 만들고, 일부러 "준비 안 됨" 상태로 띄웁니다.

```powershell
.\gradlew.bat clean test bootJar
docker build -t devops-lab:v2 .

docker stop devops-lab-v1
docker run -d --name devops-lab-incident -e LAB_READY=false -p 127.0.0.1:8088:8088 devops-lab:v2
curl.exe -i http://localhost:8088/health       # 503 NOT READY
docker logs devops-lab-incident

docker rm -f devops-lab-incident               # 문제 버전 제거
docker start devops-lab-v1                     # 이전 버전으로 복구
curl.exe -i http://localhost:8088/health       # 200 UP
curl.exe -i http://localhost:8088/version      # v1
```

장애를 확인한 시각과 복구를 확인한 시각을 적어 두세요. 그 차이가 DORA의 **실패 배포 복구 시간**입니다.

## 기록표

| 구간 | 남길 것 |
|---|---|
| Git | 변경 커밋 SHA, PR 링크 |
| CI | 실패한 실행과 성공한 실행 |
| 배포 | 배포된 커밋 SHA = 이미지 태그, `/version` 응답 |
| 복구 | 503 확인 시각, 200·v1 확인 시각 |

## 정리

실습이 끝나면 EC2 인스턴스를 **종료(Terminate)** 하고, ECR 이미지와 IAM 역할도 삭제하세요. 켜 둔 만큼 과금됩니다.
# devops-lab
