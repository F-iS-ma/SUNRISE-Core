# SUNRISE Core

[![AI 사용 여부 · 사용](ai-badge.svg)](AI_USAGE.md) · [AI 사용 내역](AI_USAGE.md)

이 프로젝트는 개발 과정에서 AI의 도움을 받았습니다.

Minecraft Java Edition 1.20.1 전용 서버에서 네더와 엔드의 개방 시간을 관리하고, 저장된 월드를 검사해 필수 구조물과 바이옴을 포함하는 범위를 찾는 모드입니다. 두 기능은 별도로 켤 수 있습니다. 클라이언트에 Core를 요구하지 않도록 설정했으며 Chunky API를 사용하지 않습니다.

**검증 상태** · Java 17에서 Forge 전체 빌드와 JUnit 테스트 10개를 통과했습니다. 배포 JAR로 로컬 전용 서버를 실행했습니다. 실제 검증 범위와 남은 확인 사항은 [전용 서버 테스트](SERVER_TESTS.md)에서 볼 수 있습니다.

## 필수 의존성

| 이름 | 버전과 검증 범위 | 설치 위치 | 공식 GitHub | 배포 |
|---|---|---|---|---|
| Minecraft Java Edition | 1.20.1 전용 서버 기동 | 전용 서버 폴더 | 서버 소스 비공개 | [공식 서버 다운로드](https://www.minecraft.net/en-us/download/server) |
| Minecraft Forge | 47.4.0 빌드 및 기동, 47.x 호환 선언 | 같은 서버 폴더 | [MinecraftForge](https://github.com/MinecraftForge/MinecraftForge) | [Forge 공식 다운로드](https://files.minecraftforge.net/) |
| Java 17 | Temurin 17.0.16+8 빌드 및 기동 | 서버 Java 런타임, 개발 시 JDK | [OpenJDK 17u](https://github.com/openjdk/jdk17u) | [Temurin 17](https://github.com/adoptium/temurin17-binaries/releases/tag/jdk-17.0.16%2B8) |
| Gradle (개발 전용) | 8.8 전체 빌드 | 저장소 Wrapper가 설치 | [Gradle](https://github.com/gradle/gradle) | [8.8](https://github.com/gradle/gradle-distributions/releases/tag/v8.8.0) |

Minecraft와 Forge 배포 페이지는 이 환경에서 접근이 차단됐습니다. Minecraft 공식 페이지는 최신판을 제공하므로 **1.20.1 서버는 해당 버전의 Forge 설치기**로 준비하세요. Java는 운영 시 최신 보안 패치가 반영된 17 계열을 권장합니다.

| 선택 호환 대상 | 용도 | 검증 |
|---|---|---|
| [Chunky](https://github.com/pop4959/Chunky) | 개장 전 청크 사전 생성 | [1.4.0 소스](https://github.com/pop4959/Chunky/tree/1.4.0)를 Forge 47.4.0에 맞춰 별도 빌드해 검증. 공식 배포 JAR은 미검증 |

## 빌드와 설치

JDK 17을 지정한 뒤 저장소 루트에서 실행합니다. Windows에서는 `gradlew.bat`을 사용합니다.

```sh
./gradlew -p verification clean test   # Forge 진입점을 제외한 독립 검사
./gradlew clean build                  # Forge 개발 환경, 테스트 및 reobfJar
```

1. 전체 빌드 성공 후 배포 파일은 `build/libs/sunrise_core-1.0.0.jar`입니다. 독립 검사 결과는 배포용이 아닙니다.
2. 별도 폴더에 Forge 1.20.1 서버를 설치하고 서버를 중지한 상태에서 JAR을 `mods/`에 넣습니다. 기존 월드와 설정은 백업합니다.
3. 서버 운영자가 Minecraft EULA를 확인하고 동의한 환경에서 Forge 서버를 실행합니다. 개발 서버는 `./gradlew runServer`이며 작업 폴더는 `run/`입니다.
4. 최초 기동 때 서버 기준 `config/sunrise_core/`에 기본 설정이 생성됩니다. UTF-8로 한 줄에 `키=값`을 쓰고 주석은 별도 줄 첫 글자에 `#`을 씁니다. 아래 명령은 **권한 레벨 3 이상** 전용입니다. 콘솔에서는 앞의 슬래시를 뺍니다. 일반 플레이어의 명령 트리에는 Core가 표시되지 않지만 직접 자동완성 패킷을 보내면 최상위 이름 `sunrise`가 반환될 수 있습니다. 설정과 보고서 값은 제안하지 않습니다.

## 차원 개방

[기본 gates.properties](src/main/resources/gates.properties)의 `enabled=true`, `zone=Asia/Seoul`을 사용합니다. `minecraft:the_nether=`와 `minecraft:the_end=`는 공란이면 계속 닫혀 있습니다. 일정을 확정했을 때만 해당 값에 현지 시각을 ISO 형식 `YYYY-MM-DDTHH:mm:ss`로 적습니다. 서버의 현실 시계가 지정 시각에 도달하는 순간부터 열립니다. 일광 절약 시간 전환으로 중복되거나 존재하지 않는 현지 시각은 거부합니다. 두 일정은 독립적이므로 운영자가 개방 순서를 정합니다.

| 명령 예시 | 동작 |
|---|---|
| `/sunrise gate status` | 적용 상태, 시간대, 수동 모드와 일정 조회 |
| `/sunrise gate open nether` | 네더 강제 개방 |
| `/sunrise gate close end` | 엔드 강제 폐쇄 |
| `/sunrise gate auto nether` | 네더 일정으로 복귀 |
| `/sunrise gate reload` | 일정과 수동 상태를 함께 다시 읽기 |

각 변경 명령은 `nether` 또는 `end`를 받습니다. 수동 값은 `manual.properties`에 차원 ID별로 `OPEN`, `CLOSED`, `AUTO` 중 하나로 저장합니다. 수동 상태가 일정에 우선하며 `enabled=false`이면 모든 차원 제어가 해제됩니다. 재적용 오류가 나면 표시된 파일과 키 또는 행을 고친 뒤 다시 적용합니다. 기존 메모리 설정은 유지됩니다. 첫 기동에서 읽기 실패 시 두 차원은 안전상 닫히며 검사는 별도로 설정됩니다.

[Forge ServerPlayer 패치](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.1/patches/minecraft/net/minecraft/server/level/ServerPlayer.java.patch)에서 차원 변경과 차원 간 순간이동의 `onTravelToDimension` 호출을 확인했습니다. Core는 플레이어의 목적지만 검사하고 같은 차원 이동과 열린 차원으로의 탈출은 허용합니다. 같은 차단 문구는 5초간 반복하지 않습니다. 차단해도 바닐라 tp 명령은 성공 문구를 출력할 수 있으므로 실제 도착 차원을 확인하세요. 다른 차원, 장비, 보스, 드래곤 토벌, 겉날개는 제어하지 않습니다.

이벤트를 건너뛰는 모드 이동은 사전에 차단된다고 보장할 수 없습니다. 10틱마다 재접속·부활·재폐쇄를 포함해 현재 위치를 확인합니다. 닫힌 차원에 있으면 오버월드 스폰 8블록 이내의 로드된 지표에서 설 수 있는 지점을 찾아 한 번 복귀를 시도합니다. 안전 지점이 없거나 다른 모드가 취소하면 무한 이동을 피하기 위해 자동 반복하지 않습니다. 운영자는 스폰을 안전하게 정비하고 열린 차원으로 직접 이동시키거나 일시 개방 후 복귀시켜 주세요.

## 월드 사전 검증

[기본 scan.properties](src/main/resources/scan.properties)의 예시를 월드에 맞게 수정합니다. `enabled=false`로 검사만 끌 수 있습니다. 서버에 등록된 차원 하나를 고르고 다음처럼 검사합니다.

```properties
enabled=true
dimension=minecraft:overworld
centerX=0
centerZ=0
radius=512
chunksPerSecond=50
structure.minecraft:village_plains=1
biome.minecraft:plains=1
```

- `structure.네임스페이스:경로`, `biome.네임스페이스:경로`에 레지스트리 ID를 씁니다. 수량을 비우면 1입니다. 구조물은 개별 구조물 ID를 쓰며 태그나 구조물 세트는 받지 않습니다.
- Chunky 등으로 대상 전체를 생성하고 저장이 끝나면 `/save-all flush` 후 월드 변경을 멈춥니다. 닫힌 차원도 서버에 등록돼 있으면 검사할 수 있습니다. 파일을 읽는 동안 다른 프로세스가 월드를 수정하면 일관된 시점의 결과를 보장할 수 없습니다.
- `/sunrise scan reload` → `/sunrise scan start` → `/sunrise scan status` 순으로 진행합니다. 같은 명령의 마지막 단어를 `pause`, `resume`, `cancel`로 바꿔 제어합니다. 처리 중인 청크까지 끝낸 후 반영됩니다. 중단 후 다시 시작하면 처음부터 읽습니다. 실행 중 설정은 취소 후 변경합니다.
- 중심에서 X와 Z 양쪽으로 반경만큼 **양 끝 포함**한 정사각형을 실제 월드 경계와 교차합니다. 블록 중심 기준 경계 최솟값 포함, 최댓값 제외입니다. 이동 중인 경계에서는 시작하지 않습니다. 구조물은 유효한 시작 정보와 조각 목록이 있는 시작 청크의 대표점 `(16x+8,16z+8)`이 범위 안이면 1회 셉니다. 참조와 외곽 조각은 세지 않습니다. 바이옴은 수직 전 구간에서 실제 팔레트 인덱스를 읽어 4×4×4 셀의 대표 블록(각 축 시작+2)이 포함될 때 셉니다. 바이옴 수는 군집 개수가 아닙니다.
- 초당 1~1000청크를 별도 스레드 하나로 읽습니다. 생성이나 강제 로드, 경계 변경은 하지 않습니다. 1.20.1 저장 형식(DataVersion 3465) 완성 청크만 판정합니다. 구버전·부분 생성·잘못된 데이터는 오류로 취급합니다. 검사 도중 월드, 경계, 데이터팩이 바뀌면 취소하고 다시 검사하세요.
- 작은 범위를 찾으려면 동일 중심에서 통과한 반경과 실패한 반경 사이를 줄여 재검사합니다. 미확인 결과는 실패 반경 판단에 쓰지 않습니다.

### 보고서와 복구

`config/sunrise_core/reports/`의 완료 파일명은 `scan status`에만 표시합니다. 보고서에는 **시드 원문, 월드 경로, 좌표**가 있으므로 서버 운영 계정만 읽게 하고 공개 저장소·채팅에 공유하지 마세요. POSIX 파일 권한은 600입니다. 각 실행마다 새 파일을 쓰며 이전 보고서는 자동 재사용하지 않습니다.

| 결과 | 해석 |
|---|---|
| `COMPLETE pass=true` | 모든 청크 확인, 전체 최소 수량 충족 |
| `FOUND` | 해당 항목의 최소 수량 충족. 전체 성공은 별도 확인 |
| `ABSENT` / `BELOW_MINIMUM` | 전체 확인 후 0건 / 일부 발견했으나 부족 |
| `UNKNOWN` | 누락, 읽기 오류 또는 중단 때문에 최소 수량 판정 불가 |
| `UNREGISTERED` | 등록되지 않은 ID. 오타, 모드 또는 데이터팩 확인 |

검사율은 시도한 청크 비율입니다. `missing`과 `errors`는 별도이며 문제 좌표는 처음 100개만 기록합니다. `sample`은 대표 좌표이며 구조물의 Y는 `*`입니다. 미생성 청크는 별도로 사전 생성하고 오류 청크는 백업과 버전을 확인합니다. `FAILED`이면 디스크 여유와 보고서 폴더 권한을 확인합니다. 서버 중단, `CANCELLED`, 임시 `.part` 파일은 성공으로 취급하지 않습니다.
