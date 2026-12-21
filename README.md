# SUNRISE Core

[![AI 사용 여부 · 사용](ai-badge.svg)](AI_USAGE.md) · [AI 사용 내역](AI_USAGE.md)

이 프로젝트는 개발 과정에서 AI의 도움을 받았습니다.

Minecraft Java Edition 1.20.1 전용 서버에서 네더와 엔드의 개방 시간을 관리하고, 저장된 월드를 검사해 필수 구조물과 바이옴을 포함하는 범위를 찾는 모드입니다. 배낭 제작과 소지 한도, 주민 거래, 인챈트 테이블, 인챈트북 가중치와 배낭 해금 토큰 획득을 설정할 수 있습니다. 클라이언트에 Core를 요구하지 않도록 설정했으며 Chunky API를 사용하지 않습니다.

**검증 상태** · Java 17에서 Forge 전체 빌드와 JUnit 테스트 26개를 통과했습니다. 배포 JAR로 로컬 전용 서버를 실행했습니다. [1.2.1 배낭 제작 및 1.2.0 전리품·해금 시험](REWARD_TESTS.md), [1.1.0 규칙 시험과 미실행 항목](RULE_TESTS.md) 및 [기존 기능 시험](SERVER_TESTS.md)을 확인하세요.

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
| Hands-On Fishing | Forge 1.1.6 | [handson-fishing](https://github.com/Pocky-l/handson-fishing) | [공식 릴리스](https://github.com/Pocky-l/handson-fishing/releases/tag/v1.1.6) |
| Diegesis | 1.0.0-beta.28, Hands-On Fishing 선행 모드 | [diegesis](https://github.com/Pocky-l/diegesis) | [공식 릴리스](https://github.com/Pocky-l/diegesis/releases/tag/v1.0.0-beta.28) |
| Starcatcher | 5.4 Forge 1.20.1 소스 검토, 동시 실행 미검증 | [starcatcher](https://github.com/wdiscute/starcatcher/tree/1.20.1) | [CurseForge](https://www.curseforge.com/minecraft/mc-mods/starcatcher) |
| Spiral Abyss | 1.0.10 차원 ID 확인, 보상 연동 없음 | [SpiralAbyss](https://github.com/PlaIsMe/SpiralAbyss/tree/1.20.1) | 차원 식별에 설치 불필요 |

Core는 서버에만 설치합니다. 배낭을 사용할 때는 Backpacked와 그 필수 의존성 Framework의 **Forge 1.20.1용** 파일을 서버와 클라이언트 양쪽에 설치하세요. Backpacked와 Framework는 배포처 접근 제한으로 공식 소스를 별도 빌드해 시험했습니다. 선택 모드는 Core에 포함되지 않습니다.

## 빌드와 설치

JDK 17을 지정한 뒤 저장소 루트에서 실행합니다. Windows에서는 `gradlew.bat`을 사용합니다.

```sh
./gradlew -p verification clean test   # Forge 진입점을 제외한 독립 검사
./gradlew clean build                  # Forge 개발 환경, 테스트 및 reobfJar
```

1. 전체 빌드 성공 후 배포 파일은 `build/libs/sunrise_core-1.2.1.jar`입니다. 독립 검사 결과는 배포용이 아닙니다.
2. 별도 폴더에 Forge 1.20.1 서버를 설치하고 서버를 중지한 상태에서 JAR을 `mods/`에 넣습니다. 기존 월드와 설정은 백업합니다.
3. 서버 운영자가 Minecraft EULA를 확인하고 동의한 환경에서 Forge 서버를 실행합니다. 개발 서버는 `./gradlew runServer`이며 작업 폴더는 `run/`입니다.
4. 최초 기동 때 서버 기준 `config/sunrise_core/`에 기본 설정이 생성됩니다. UTF-8로 한 줄에 `키=값`을 쓰고 주석은 별도 줄 첫 글자에 `#`을 씁니다. 아래 명령은 **권한 레벨 3 이상** 전용입니다. 콘솔에서는 앞의 슬래시를 뺍니다. 일반 플레이어의 명령 트리에는 Core가 표시되지 않지만 직접 자동완성 패킷을 보내면 최상위 이름 `sunrise`가 반환될 수 있습니다. 설정과 보고서 값은 제안하지 않습니다.

## 서버 규칙

서버의 [`config/sunrise_core/rules.properties`](src/main/resources/rules.properties)를 수정한 뒤 **`/reload`** 또는 서버 재시작으로 적용합니다. `/reload`는 데이터팩 전체를 다시 읽습니다. `/sunrise rules status`에서 적용값과 Backpacked 연동 여부를 확인하세요. 기존 세 키는 필수이며 새 키 `blockBackpackCrafting`은 생략해도 기본값 `true`가 적용됩니다. 각 값은 소문자 `true` 또는 `false`로 지정합니다. 잘못된 설정은 모든 규칙이 이전 상태를 유지하며 첫 기동 오류 시 기본값을 사용합니다.

| 키 | 기본값 | 켰을 때 |
|---|---|---|
| `limitBackpacks` | `true` | 장착, 인벤토리, 보조손, 커서의 Backpacked 배낭을 플레이어별로 합산해 추가 취득을 막습니다. |
| `blockBackpackCrafting` | `true` | 배낭을 소지하지 않은 경우에도 `backpacked:backpack`을 결과로 만드는 기본 및 대체 조합을 차단합니다. |
| `blockVillagerTrades` | `true` | 주민의 거래 화면 진입과 거래를 막습니다. 떠돌이 상인과 별도 상인, 주민의 거래 외 행동은 허용합니다. |
| `blockEnchantingTables` | `true` | 결과가 `minecraft:enchanting_table`인 제작법을 동기화 전에 제거하고 설치된 테이블의 사용을 막습니다. 테이블을 재료로 쓰는 제작법과 모루는 유지합니다. |

규칙을 켜면 이미 열린 제한 대상 거래·인챈트 메뉴도 닫힙니다. 거부 안내는 당사자에게만 전송하며 같은 동작이 이어지는 동안 억제합니다. 해당 규칙을 끄고 다시 로드하면 원래 동작으로 돌아갑니다.

**기본 배낭 지급은 별도 시스템에서 처리합니다.** Core는 접속 시 배낭을 지급하지 않습니다. 제작 금지와 1개 소지 제한은 독립적으로 적용됩니다. 배낭을 재료로 사용하는 다른 조합, 기존 배낭의 보관·장착, 해금 토큰 사용은 제작 금지 대상에 포함되지 않습니다. 제작을 다시 허용하려면 `blockBackpackCrafting=false`를 설정하고 `/reload`하세요.

### Backpacked 수납 칸 설정과 이전

새 배낭은 **9칸으로 시작해 45칸까지** 확장합니다. 생존 모드에서 `backpacked:unlock_token` 1개가 수납 칸 1개를 열며 36개면 전부 열립니다. 토큰은 배낭 소지 수에 포함되지 않습니다. 해금과 결제는 Backpacked가 담당합니다. Core는 토큰을 획득하는 경로만 추가하고 기존 TOML과 배낭 NBT를 변경하지 않습니다.

1. **월드·플레이어 데이터·설정을 함께 백업**하세요. 기존 54칸 서버에서는 먼저 기존 설정으로 오프라인 플레이어와 외부 보관함의 배낭까지 확인합니다. 46~54칸의 아이템과 여분 장착 배낭을 상자로 옮기세요. 전체 해금을 끄면 10~45칸도 잠길 수 있으므로 **첫 9칸 외의 내용물은 모두 옮기는 것이 안전합니다**. [원본 모드](https://github.com/MrCrayfish/Backpacked/blob/a76f5d1649b81cffe3bef695ea4dd317b8110947/common/src/main/java/com/mrcrayfish/backpacked/BackpackHelper.java#L150-L160)는 줄어든 슬롯의 물품을 월드에 내보낼 수 있습니다.
2. 서버를 중지합니다. 아래 두 예시에서 해당 키만 기존 섹션에 병합하세요. 파일 전체 교체와 중복 섹션 추가는 피하세요. 장착 및 증강 칸의 결제 설정은 그대로 둡니다.

| 서버 파일과 예시 | 설정할 값 |
|---|---|
| [`config/backpacked.server.toml`](examples/backpacked.server.toml) | `[backpack]`의 `inventorySizeColumns = 9`, `inventorySizeRows = 5`. beta.9의 [실제 크기 조회](https://github.com/MrCrayfish/Backpacked/blob/a76f5d1649b81cffe3bef695ea4dd317b8110947/common/src/main/java/com/mrcrayfish/backpacked/item/BackpackItem.java#L49-L57)에 쓰입니다. |
| [`config/backpacked.backpack.toml`](examples/backpacked.backpack.toml) | `[equipable]`의 `maxEquipable = 1`, `[inventory.size]`의 `columns = 9`, `rows = 5` |
| 같은 파일의 `[inventory.slots]` | `initialUnlockedSlots = 9`, `unlockAllSlots = false`, `allowUnlockingUsingUnlockToken = true` |
| 같은 파일의 `[inventory.slots.unlockCost]` | `paymentType = "ITEM"`, `paymentItem = "backpacked:unlock_token"`, `useCustomCosts = false`, `minCost = 1`, `maxCost = 1` |

3. 재시작 후 `/sunrise rules status`의 `limitBackpacks=true`, `Backpacked=true`를 확인합니다. 생존 플레이어가 커서 또는 인벤토리의 토큰으로 해금하는지 확인하세요. [원본 결제 코드](https://github.com/MrCrayfish/Backpacked/blob/a76f5d1649b81cffe3bef695ea4dd317b8110947/common/src/main/java/com/mrcrayfish/backpacked/inventory/container/UnlockableController.java#L91-L149)는 수납용 결제 유형이 EXPERIENCE면 경험치도 허용합니다. 크리에이티브는 원본의 무료 해금 규칙을 따릅니다. 이미 열린 칸에는 추가 비용이 없으며 Core는 다른 토큰 사용처를 만들지 않습니다.

## 인챈트북과 해금 토큰 획득

서버의 [`config/sunrise_core/rewards.properties`](src/main/resources/rewards.properties)를 수정하고 `/reload` 또는 재시작한 뒤 `/sunrise rewards status`로 확인하세요. 설정 오류 시 마지막 정상 설정을 사용합니다. 처음부터 잘못된 파일이면 보상 변경을 적용하지 않습니다. Backpacked나 토큰 아이템이 없으면 토큰 경로만 중지하고 로그를 남깁니다.

| 키 | 초기값 | 설명 |
|---|---|---|
| `fishingBooks`, `structureBooks` | 각각 `true` | 낚시 보물과 구조물 전리품에서 인챈트북 가중치 변경을 각각 켭니다. |
| `bookMultiplier` | `2` | 기본 가중치에 곱하는 정수 1~100. 1은 원래 값입니다. |
| `tokens` | `true` | 농사·사냥·낚시 토큰 획득을 함께 켭니다. 기존 토큰 결제는 Backpacked 설정을 따릅니다. |
| `tokenWeight` | `1` | **미확정 시험값**. 보물 안에서 경쟁하는 가중치 0~1,000,000. 0은 세 경로 모두 끕니다. |
| `tokenCount` | `1` | 한 번 당첨될 때 받는 토큰 수 1~64 |
| `baseTreasureChance` | `0.05` | 보정 없는 개방 수역에서 보물로 진입하는 기준 확률 B(0~1). 농사와 사냥에만 사용합니다. |
| `baseWeightOverride` | `0` | 0은 책 조정 후 토큰을 제외한 보물 가중치 합 W를 자동 계산합니다. 외부 모드 보정 시 1~100,000,000으로 직접 지정합니다. |
| `crops` | 밀·당근·감자·사탕무·네더 사마귀·코코아·달콤한 열매 | 쉼표로 구분한 블록 ID. 생존 계열 플레이어의 성숙한 작물 파괴 또는 성공한 우클릭으로 실제 제거·성장 단계 초기화 시 추첨합니다. `CropBlock`과 정수 `age`를 지원합니다. |
| `monsters` | 좀비 등 [기본 목록](src/main/resources/rewards.properties) | 쉼표로 구분한 엔티티 ID. 플레이어가 처치한 `Mob` 중 `Enemy`에 한정합니다. 두 대상 목록은 각각 비우면 해당 경로가 꺼집니다. |
| `excludedDimensions` | `spiral_abyss:spiral_abyss` | 사냥에서 제외할 차원 ID 목록. 비경에서 일반 몬스터 처치로 추가 지급하지 않습니다. |

**계산 예시** · 1.20.1 기본 낚시 보물 6종의 가중치 합은 6입니다. 책만 1에서 2로 올리면 W=7입니다. 토큰 가중치 w=1이면 T=w/(W+w)=12.5%, 농작물 한 포기와 몬스터 한 마리의 확률 P=B×T=0.625%입니다. 기본 낚시 한 번당 인챈트북 확률은 5%×2/8=1.25%입니다. 실제 낚시에는 P를 다시 곱하지 않습니다.

- 낚시 보물 `minecraft:gameplay/fishing/treasure`와 구조물 `chests/`, `archaeology/` 경로의 인챈트북 및 인챈트 함수가 붙은 책만 조정합니다. 기존 인챈트 함수·레벨·조건·다른 항목의 가중치·행운 보정은 유지합니다. 비경 전리품은 제외합니다. 비경 보상, 산타 선물과 날씨 이벤트는 구현하지 않습니다.
- 토큰은 보물 단일 풀의 단일 추첨에만 참여합니다. 이미 토큰이 있거나 여러 풀·반복 추첨을 쓰는 경우 Core 토큰 지급을 중지합니다. 모드가 다른 테이블을 직접 호출하거나 추첨 후 다시 지급하는 경우는 별도 점검하세요.
- 운영 환경에서는 기본 장비로 추가 효과 없이 개방 수역에서 전리품이 나온 횟수와 보물 진입 횟수를 세어 B를 보정하세요. 모드가 조건·태그·추가 가중치를 쓰면 해당 조건을 만족하는 **책 변경 후** 항목의 유효 가중치 합을 W로 지정합니다. 설정 재적용 후 상태 명령의 B·T·P와 실측값을 비교하세요. 날씨·행운 등 일시적인 낚시 보너스는 농사와 사냥 기준값에 반영하지 않습니다.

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
