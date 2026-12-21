# SUNRISE Core

[![AI 사용 여부 · 사용](ai-badge.svg)](AI_USAGE.md) · [AI 사용 내역](AI_USAGE.md)

이 프로젝트는 개발 과정에서 AI의 도움을 받았습니다.

Minecraft Java Edition 1.20.1 전용 서버에서 네더와 엔드의 개방 시간을 관리하고, 저장된 월드를 검사해 필수 구조물과 바이옴을 포함하는 범위를 찾는 모드입니다. 배낭 소지 한도, 주민 거래, 인챈트 테이블 규칙도 각각 설정할 수 있습니다. 클라이언트에 Core를 요구하지 않도록 설정했으며 Chunky API를 사용하지 않습니다.

**검증 상태** · Java 17에서 Forge 전체 빌드와 JUnit 테스트 16개를 통과했습니다. 배포 JAR로 로컬 전용 서버를 실행했습니다. [1.1.0 규칙 시험과 미실행 항목](RULE_TESTS.md) 및 [기존 기능 시험](SERVER_TESTS.md)을 확인하세요.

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

| 선택 연동 | 시험 버전 | 공식 GitHub | 배포 |
|---|---|---|---|
| Backpacked | 3.0.0-beta.9 | [1.20.1 소스](https://github.com/MrCrayfish/Backpacked/tree/a76f5d1649b81cffe3bef695ea4dd317b8110947) | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/backpacked) |
| Framework | 0.8.0 | [Framework](https://github.com/MrCrayfish/Framework) | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/framework) |

Core는 서버에만 설치합니다. 배낭을 사용할 때는 Backpacked와 그 필수 의존성 Framework의 **Forge 1.20.1용** 파일을 서버와 클라이언트 양쪽에 설치하세요. 시험에는 배포처 접근 제한으로 공식 소스를 별도 빌드했습니다. 두 모드는 Core에 포함되지 않습니다.

## 빌드와 설치

JDK 17을 지정한 뒤 저장소 루트에서 실행합니다. Windows에서는 `gradlew.bat`을 사용합니다.

```sh
./gradlew -p verification clean test   # Forge 진입점을 제외한 독립 검사
./gradlew clean build                  # Forge 개발 환경, 테스트 및 reobfJar
```

1. 전체 빌드 성공 후 배포 파일은 `build/libs/sunrise_core-1.1.0.jar`입니다. 독립 검사 결과는 배포용이 아닙니다.
2. 별도 폴더에 Forge 1.20.1 서버를 설치하고 서버를 중지한 상태에서 JAR을 `mods/`에 넣습니다. 기존 월드와 설정은 백업합니다.
3. 서버 운영자가 Minecraft EULA를 확인하고 동의한 환경에서 Forge 서버를 실행합니다. 개발 서버는 `./gradlew runServer`이며 작업 폴더는 `run/`입니다.
4. 최초 기동 때 서버 기준 `config/sunrise_core/`에 기본 설정이 생성됩니다. UTF-8로 한 줄에 `키=값`을 쓰고 주석은 별도 줄 첫 글자에 `#`을 씁니다. 아래 명령은 **권한 레벨 3 이상** 전용입니다. 콘솔에서는 앞의 슬래시를 뺍니다. 일반 플레이어의 명령 트리에는 Core가 표시되지 않지만 직접 자동완성 패킷을 보내면 최상위 이름 `sunrise`가 반환될 수 있습니다. 설정과 보고서 값은 제안하지 않습니다.

## 서버 규칙

서버의 [`config/sunrise_core/rules.properties`](src/main/resources/rules.properties)를 수정한 뒤 **`/reload`** 또는 서버 재시작으로 적용합니다. `/reload`는 데이터팩 전체를 다시 읽습니다. `/sunrise rules status`에서 적용값과 Backpacked 연동 여부를 확인하세요. 세 키를 모두 쓰고 값은 소문자 `true` 또는 `false`로 지정합니다. 잘못된 설정은 세 값 모두 이전 상태를 유지하며 첫 기동 오류 시 기본값을 사용합니다.

| 키 | 기본값 | 켰을 때 |
|---|---|---|
| `limitBackpacks` | `true` | 장착, 인벤토리, 보조손, 커서의 Backpacked 배낭을 플레이어별로 합산해 추가 취득을 막습니다. |
| `blockVillagerTrades` | `true` | 주민의 거래 화면 진입과 거래를 막습니다. 떠돌이 상인과 별도 상인, 주민의 거래 외 행동은 허용합니다. |
| `blockEnchantingTables` | `true` | 결과가 `minecraft:enchanting_table`인 제작법을 동기화 전에 제거하고 설치된 테이블의 사용을 막습니다. 테이블을 재료로 쓰는 제작법과 모루는 유지합니다. |

규칙을 켜면 이미 열린 제한 대상 거래·인챈트 메뉴도 닫힙니다. 거부 안내는 당사자에게만 전송하며 같은 동작이 이어지는 동안 억제합니다. 해당 규칙을 끄고 다시 로드하면 원래 동작으로 돌아갑니다.

### Backpacked 적용 순서

1. **기존 월드, 플레이어 데이터와 설정을 백업**합니다. 기존 설정에서 오프라인 플레이어를 포함한 전원의 여분 장착 배낭을 먼저 상자 등에 보관합니다. 정리가 끝나기 전에는 장착 한도를 낮추지 마세요. [원본의 목록 조회](https://github.com/MrCrayfish/Backpacked/blob/a76f5d1649b81cffe3bef695ea4dd317b8110947/common/src/main/java/com/mrcrayfish/backpacked/BackpackHelper.java#L150-L160)가 슬롯 수를 맞추면서 초과 장비를 월드에 내보낼 수 있습니다.
2. 서버를 중지하고 `config/backpacked.backpack.toml`의 `[equipable]`에서 `maxEquipable = 1`로 설정합니다. Core는 이 파일을 덮어쓰지 않습니다. 장착 한도만으로 직접 소지 수량은 제한되지 않습니다.
3. 54칸 서버에서는 `config/backpacked.server.toml`의 `[backpack]`에서 `inventorySizeColumns = 9`, `inventorySizeRows = 6`인지 확인하세요. 시험한 beta.9의 [BackpackItem](https://github.com/MrCrayfish/Backpacked/blob/a76f5d1649b81cffe3bef695ea4dd317b8110947/common/src/main/java/com/mrcrayfish/backpacked/item/BackpackItem.java#L49-L57)은 이 값을 사용합니다. `backpacked.backpack.toml`의 `[inventory.size]`도 9×6으로 맞추고 54칸 전체를 개방하려면 `[inventory.slots]`의 `unlockAllSlots = true`를 확인하세요.
4. 재시작 후 `limitBackpacks=true`, `Backpacked=true`를 확인합니다. 연동이 꺼지거나 모드가 없으면 `Backpacked=false`입니다. 모드를 설치하고 제한을 켰는데도 false면 로그와 버전을 확인하세요. 외부 상자에는 여러 개를 둘 수 있고 기존 초과분은 옮기거나 내려놓을 수 있습니다. 장착·해제와 일대일 교환에는 원본 모드의 제한이 적용됩니다.

### 호환 범위

Forge 이벤트가 없는 슬롯 변경 직전, 반복 빠른 이동, 크리에이티브 슬롯 설정, 주민 거래 시작과 인챈트 실행은 전용 서버 Mixin으로 검사합니다. 상인 종류와 블록 위치 확인, 드래그 초기화에 접근 변환기를 사용합니다. Backpacked는 선택적으로 연결하고 슬롯 수를 바꾸는 도우미 호출 없이 장착 데이터를 읽습니다. 선반·도크는 원본의 클릭 판정 메서드를 사용합니다. 버전 변경 시 매핑, 해당 메서드와 다른 모드의 메뉴 변경을 다시 확인하세요.

관리자 지급 명령, 자체 인벤토리를 직접 수정하는 모드, 자체 제작 시스템이나 결과를 동적으로만 만드는 제작법은 별도 확인이 필요합니다. [서버 규칙 시험 기록과 재현 방법](RULE_TESTS.md)을 참고하세요.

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
