# Dash 디자인 시스템

## 목적

이 문서는 Dash의 iOS와 Android 화면에 적용하는 공통 UI 계약이다. 같은 데이터·상태·화면 폭에서 두 앱은 같은 디자인과 동작을 제공한다. 앱 화면의 플랫폼별 표현 차이는 [기본 상단 바](#navigation-bar)와 지도 SDK가 직접 그리는 영역에 한해 허용한다. 레이아웃, 문구, 색상, 아이콘 형상, 상태 표시, 버튼 순서와 실행 결과가 비교 대상이다. 앱 밖의 [라이브 도착 정보](#라이브-도착-정보)는 시스템 알림과 Live Activity가 지원하는 배치·강조·갱신 범위에서 같은 차량 순서와 시간 의미를 유지한다.

화면 구현에서 새로운 간격, 높이, radius, 선택 표현을 임의로 만들지 않는다. 새로운 값이 필요하면 먼저 이 문서에 사용 목적과 예외 범위를 기록한다.

기능을 설계하거나 검수할 때는 [컴포넌트 카탈로그](component-catalog.md)에서 SwiftUI·Compose의 실제 구현 이름, 사용 화면과 알려진 차이를 확인한다.

## 원칙

1. 뒤로 가기, 초점 이동, 스크린 리더와 글자 확대는 각 OS의 입력·접근성 API에 연결하고 앱에 보이는 컨트롤과 화면 전환 결과는 공통 계약을 따른다.
2. 빠른 비교가 필요한 데이터는 평면 목록, 독립적인 상태 정보와 독립된 선택 단위는 card로 표현한다. grouped surface는 서로 의존하는 입력값 묶음에만 사용한다.
3. 같은 의미의 상태는 모든 화면에서 같은 시각 문법을 사용한다.
4. 높이는 텍스트가 커질 수 있도록 고정값보다 최소 높이와 padding으로 정의한다.
5. 콘텐츠 표면에는 그림자를 사용하지 않고 Divider 또는 얇은 stroke를 사용한다.

플랫폼 참고 기준:

- [Apple Human Interface Guidelines](https://developer.apple.com/design/human-interface-guidelines/)
- [Material Design](https://m3.material.io/)

아래 기본 레이아웃 수치는 iOS의 pt와 Android의 dp에 같은 값으로 적용한다. 글자 토큰은 기본 크기에서 같은 위계를 갖도록 pt·sp로 매핑하고 사용자 글자 크기 설정에 따라 확장한다.

## Foundations

### Color

라이트·다크 모드는 OS 설정을 따른다. iOS는 `r.color`에서 앱의 색상 에셋을, Android는 `DashTheme`에서 `MaterialTheme.colorScheme`을 사용한다. 표의 값은 sRGB 기준이다.

| Token | 라이트 | 다크 | SwiftUI · Compose | 용도 |
|---|---|---|---|---|
| `background` | `#F8FAFC` | `#0F1216` | `background` · `background` | 화면 배경 |
| `surface` | `#FFFFFF` | `#1D2228` | `surface` · `surface` | 입력란, 카드, 기본 타일, 확인창, 지도 검색창, 홈 위치 버튼 |
| `textPrimary` | `#111111` | `#F4F6F8` | `textPrimary` · `onSurface`, `onBackground` | 제목, 본문, 입력값 |
| `textSecondary` | `#6B7280` | `#B2B9C4` | `textSecondary` · `onSurfaceVariant` | 설명, 메타데이터, 입력 안내 문구, 갱신 후 경과 시간 |
| `brand` | `#2ECCB4` | `#2ECCB4` | `brandMint` · `primary` | 주요 액션, 선택, 초점, 로딩 |
| `destructive` | `#D82F38` | `#D82F38` | `destructive` · `error` | 삭제와 파괴적 액션 |

- 이름·검색 입력란의 안내 문구와 홈의 갱신 후 경과 시간은 `textSecondary`를 불투명도 100%로 사용한다.
- 구분선과 기본 외곽선은 `textSecondary` 25%, 선택 배경은 `brand` 8%, 비활성 콘텐츠는 전체 불투명도 45%를 기본값으로 한다. 그림자와 확인창 뒤의 가림막은 검정이며 가림막의 불투명도는 32%다.
- 민트색 채움 버튼의 제목과 새로고침 아이콘은 두 모드 모두 흰색이다. 지도 마커의 흰색 테두리는 불투명도 80%로 유지한다.

#### 정류장 마커

지도와 목록에서 같은 A/B/C 문자는 같은 선택 상태와 색 조합을 사용한다. 문자와 원형 배경의 명암비는 4.5:1 이상이어야 한다.

| 상태 | 원형 배경 | 문자 | 라이트 명암비 | 다크 명암비 |
|---|---|---|---|---|
| 선택 | `brand` | 두 모드 모두 `#111111` | 9.36:1 | 9.36:1 |
| 미선택 | `textSecondary` | `surface` | 4.83:1 | 8.10:1 |

#### 모드별 검수

1. 홈, 탑승 지점 목록, 편집, 정류장 추가, 노선 선택을 양쪽 앱에서 같은 데이터·상태·폭·글자 크기로 맞춘다. 라이트와 다크 각각에서 기본 글자와 확대 글자를 비교한다.
2. 홈 갱신 10초 뒤의 경과 시간, 빈 이름·검색 입력란, 삭제 확인창, 선택·미선택 행과 타일, 로딩·오류·빈 결과, 비활성 액션을 확인한다.
3. 정류장 A와 B를 번갈아 선택하고 시스템 모드를 바꾼다. 지도와 목록의 마커가 함께 바뀌며 선택과 입력값이 유지되는지 확인한다. 지도 SDK의 바탕 지도와 자체 조작 요소는 비교에서 제외한다.

### Spacing

| Token | Value | 용도 |
|---|---:|---|
| `xxSmall` | 4pt | 아이콘과 짧은 텍스트 사이 |
| `xSmall` | 8pt | 밀접한 요소 사이 |
| `small` | 12pt | 행 내부 요소와 control 주변 |
| `medium` | 16pt | 화면·목록 좌우 여백, 기본 control padding |
| `large` | 24pt | 섹션 사이와 화면 상하 여백 |
| `xLarge` | 32pt | 강한 섹션 분리만 허용 |

기본 화면과 목록의 좌우 여백은 `16pt`이다. 지도 위 검색창처럼 콘텐츠 위에 뜨는 overlay도 별도 예외가 없으면 `16pt`를 사용한다.

### Typography

| Token | Value | 용도 |
|---|---|---|
| `screenTitle` | 24pt regular | 홈 탑승 지점 선택기, 도착 카드의 분 단위 |
| `sectionTitle` | 17pt semibold | 섹션 제목 |
| `input` | 20pt regular | 단일 행 입력값 |
| `rowTitle` | 20pt medium | 일반 행 제목 |
| `selectedRowTitle` | 20pt semibold | 선택 행 제목 |
| `routeTileNumber` | 23pt semibold | 노선 선택 tile의 노선 번호 |
| `body` | 16pt regular | 본문과 행 보조 정보 |
| `metadata` | 14pt regular | 식별자와 부가 정보 |
| `caption` | 12pt regular | 작은 상태 및 indicator |
| `navigationAction` | 17pt semibold | 저장·완료 같은 텍스트 액션 |
| `arrivalRoute` | 40pt semibold | 도착 카드 노선 번호 |
| `arrivalValue` | 48pt | 도착까지 남은 시간 |

구현은 이 의미 기반 token을 사용하고 Dynamic Type에서 줄바꿈과 높이 증가를 허용한다.

Android의 `DashType`은 기본 글자 크기에서 SwiftUI와 같은 행 높이를 얻도록 글자 크기와 줄 높이를 함께 지정한다. 메타데이터는 14/17sp, 본문은 16/19sp, 섹션 제목은 17/21sp, 행 제목은 20/24sp다. 긴 이름과 큰 글씨는 줄바꿈으로 수용하고, 편집 행과 도착 카드의 전체 높이는 콘텐츠가 결정한다.

### Size

| Token | Value | 용도 |
|---|---:|---|
| `minimumTouchTarget` | 44pt | iOS의 모든 버튼과 선택 영역 |
| `textFieldHeight` | 52pt | 단일 행 입력 |
| `primaryButtonHeight` | 56pt | 화면 주요 액션 |
| `utilityButtonSize` | 64pt | 지도·새로고침 floating 원형 버튼 |
| `compactRowMinHeight` | 56pt | 한 줄 행 |
| `standardRowMinHeight` | 72pt | 두 줄 행 |
| `richRowMinHeight` | 88pt | 세 줄 이상 또는 줄바꿈 가능한 행 |
| `editStopRowMinHeight` | 116pt | 편집 화면의 정류장명·번호·선택 노선 요약 행 |
| `arrivalCardMinHeight` | 132pt | 홈 도착 카드 |
| `dialogMinHeight` | 176pt | 삭제 확인창 |
| `rowVerticalPadding` | 14pt | 목록 행 상하 padding |
| `selectionTileMinWidth` | 96pt | 노선 번호가 한 줄에 들어가는 경우의 타일 최소 폭 |
| `selectionRailWidth` | 4pt | 단일 선택 rail |
| `selectionTileMinHeight` | 68pt | 노선 선택 tile |
| `selectionTileIndicatorSize` | 18pt | 선택 check circle |
| `mapMarkerSize` | 32pt | 지도 marker |
| `listMarkerSize` | 48pt | 목록 marker |

편집 행·도착 카드·삭제 확인창은 기본 글꼴에서 한글 대체 글꼴과 기본 줄 높이 차이를 흡수하도록 양쪽 플랫폼에서 같은 최소 높이를 사용한다. 내용은 세로 중앙에 두고 글자 확대나 줄바꿈에 필요한 높이가 더 크면 전체 영역을 늘린다.

### Radius

| Token | Value | 용도 |
|---|---:|---|
| `control` | 12pt | TextField와 일반 버튼 |
| `surface` | 16pt | grouped surface와 status card |
| `selectionRail` | 0pt | 목록 경계와 일치하는 rail |
| `capsule` | capsule | 검색창과 pill 형태 control |

### Elevation

- 홈 상단의 탑승 지점 선택기, 목록, 입력, grouped surface, card는 그림자를 사용하지 않는다.
- 화면 위에 뜨는 floating action과 utility button만 `black 12% / radius 8 / y 3` 그림자를 사용한다.
- overlay search field는 `black 10% / radius 8 / y 2`를 사용한다.
- Android는 `DashShadow`에서 검색창과 하단 유틸리티 버튼의 그림자 색·반경·수직 오프셋을 지정한다.
- 같은 반경을 지정해 390 너비에서 비교하면 Compose 그림자가 SwiftUI보다 가장자리에서 더 빨리 옅어진다. 같은 농도와 퍼짐을 내기 위해 Android의 `dropShadow`에 전달하는 반경만 기준값의 1.6배로 변환한다. 투명도와 수직 오프셋은 공통값을 유지한다.

## Components

### Navigation bar

- 홈과 상세 화면은 플랫폼 기본 상단 바를 사용한다. 높이, 내부 여백, 제목 서체, 뒤로 버튼의 표시와 전환 효과는 시스템에 맡긴다. 상단 안전 영역은 한 번만 적용한다.
- 홈은 왼쪽에 탑승 지점 선택기, 오른쪽에 편집·목록 액션을 둔다. 첫 도착 카드는 상단 바 구분선 아래에서 `medium`(16)만큼 띄우며 카드 사이는 `small`(12)이다.
- 선택기 전체에는 배경과 그림자를 두지 않는다. 지름 32의 `brand` 원 가운데 흰색 위치 화살표(18)를 넣고, `xSmall`(8) 간격으로 지점명을 표시한다. 선택된 지점명 뒤에는 4 간격으로 보조색 chevron(16)을 둔다. 세 요소는 세로 중앙에 정렬하며 주변 여백까지 하나의 터치 영역으로 사용한다.
- 활성 선택기를 누르는 동안만 원과 아이콘·지점명·chevron 전체에 `pressed`(불투명도 80%)를 적용한다. 캡슐 배경이나 물결 효과는 표시하지 않는다. 손을 떼거나 입력을 취소하거나 비활성 상태로 바뀌면 눌림 효과를 해제한다. 취소·비활성 상태에서는 지점이 바뀌지 않는다.
- 선택기는 하나의 버튼으로 읽히며 키보드로도 조작할 수 있어야 한다. iOS는 기본 포커스 표시를 유지한다. Android는 키보드 포커스가 있을 때 `textPrimary` 색의 두께 2, 모서리 반경 12인 윤곽선을 표시한다.
- 선택기의 최대 폭은 220이다. iOS는 우측 액션을 위해 화면 너비의 절반을 넘지 않도록 하고 Android는 상단 바의 제목 영역 안에 둔다. 긴 이름은 한 줄 끝에서 줄임표로 처리한다.
- 상세 화면은 왼쪽 뒤로 가기, 가운데 제목, 필요한 경우 오른쪽 액션을 둔다. 앱이 지정한 제목·아이콘·액션 순서·활성 조건은 두 플랫폼에서 같다. 주요 텍스트 액션에는 `navigationAction`과 `brand`를 사용한다.
- iOS는 기존 `NavigationStack`에서 제목을 inline으로 표시하고 `.toolbar`에 앱의 컨트롤을 넣는다. 시스템 뒤로 버튼과 가장자리 스와이프를 유지한다. 상단 바 배경에는 `background`를 사용하며 바 바로 아래에 `DashListDivider` 하나를 여백 없이 둔다.
- Android는 `Scaffold.topBar`에 홈 `TopAppBar`, 상세 `CenterAlignedTopAppBar`를 넣는다. 기본 인셋을 유지하고 바 아래에 `DashDivider` 하나만 둔다. 본문은 `Scaffold`가 제공한 여백을 적용한다.
- 기본·확대 글자에서 선택기, 제목, 편집·저장·완료 액션이 서로 겹치지 않는지 확인한다. 뒤로 버튼과 시스템 뒤로 제스처는 같은 화면과 상태로 돌아가야 한다.

### 탑승 지점 이름표 메뉴

- `DashBoardingPointMenu`는 홈 선택기 아래에서 지점을 한 번에 바꾸는 공용 메뉴다. 관리용 평면 목록 행에는 노선 요약과 편집·삭제 액션이 필요하다. 이 메뉴에서는 홈을 볼 수 있도록 지점명 폭만큼만 이름표를 펼친다.
- 선택기의 chevron은 닫혀 있을 때 아래쪽, 열리면 위쪽을 가리킨다. 홈은 검정 32%로 가리고 선택기와 이름표는 가리지 않는다. 가림막을 눌러도 뒤쪽 액션이 실행되지 않는다.
- 상단 바 아래 8부터 시작해 이름표를 왼쪽에 붙이고 세로 간격은 8로 둔다. 이름표 배경은 `surface`, 오른쪽 위·아래 반경은 16, 안쪽 여백은 왼쪽 18, 오른쪽 28, 위아래 14다. 오른쪽 화면 여백을 최소 16 남기고 긴 이름은 줄바꿈한다. 목록이 길면 세로로 스크롤한다.
- 기본 글자는 `rowTitle`이다. 현재 지점에는 `selectedRowTitle`, 왼쪽 4의 `brand` 표시선과 8% 선택 배경을 함께 적용한다. 스크린 리더에 펼침 여부와 현재 선택을 알린다. 뒤로 가기나 Escape로 닫을 수 있고 닫은 뒤 선택기로 초점을 돌린다.
- 가림막은 140ms에 걸쳐 나타난다. 이름표는 각자 자기 폭만큼 왼쪽 바깥에서 200ms 동안 제자리로 이동한다. 감속 곡선은 cubic-bezier(0.18, 0.8, 0.22, 1)이다. 위에서부터 32ms씩 늦춰 등장하고 긴 목록의 최대 대기는 160ms다. 닫을 때는 가림막과 이름표가 120ms 동안 함께 사라진다. 동작 줄이기나 애니메이션 끄기가 적용되면 이동과 시차를 생략한다.

### 조회 상태

- 정류장 정보 아래의 노선 조회 상태는 32 간격을 두고 중앙에 배치한다. 로딩은 크기 24의 민트색 원형 표시 하나로 나타낸다. 오류 안내와 재시도 액션은 각각 한 번만 표시한다.
- 삭제 확인창에는 대상과 취소·삭제 액션을 함께 표시한다. 저장된 지점 삭제와 편집 초안에서 정류장을 제거하는 동작은 [화면별 기준](design-language.md)을 따른다.
- 삭제 확인창은 검정 32% 배경 위에 폭 최대 320, 모서리 16, 안쪽 여백 24의 표면을 둔다. 제목·본문·버튼 영역 간격은 12다. 오른쪽으로 정렬한 취소·삭제 버튼은 각각 최소 48×48, 좌우 여백 8을 적용한다. 한 줄에 들어가지 않으면 같은 순서로 위아래에 배치한다.

### Action hierarchy

- 새 항목 진입은 navigation bar의 `+` 아이콘을 사용한다.
- 편집값 저장과 선택 완료는 navigation bar의 brand 텍스트 액션(`저장`, `완료`)을 사용한다.
- 다음 화면으로 이동하는 추가 액션은 brand 텍스트와 plus를 사용하는 inline action으로 둔다.
- 현재 화면에서 선택 결과를 즉시 적용하는 단일 액션만 brand 배경 primary button을 사용한다.

### Flat list row

- 외부 rounded container를 사용하지 않는다.
- 목록은 화면 폭을 사용한다. 행 콘텐츠만 좌우 `16pt` inset을 사용한다.
- 행 콘텐츠는 상하 `14pt` padding을 사용한다.
- 제목과 보조 문구의 기본 간격은 `spacingXSmall`이다. iOS는 본문 기준 `@ScaledMetric`으로 8pt를, Android는 8sp를 dp로 변환해 글자 설정에 연동한다. 좌우 16·상하 14의 외곽 여백은 고정하고 두 문구를 한 묶음으로 세로 중앙에 둔다. 줄바꿈이 필요하면 행 높이를 늘린다.
- 콘텐츠에 따라 compact, standard, rich 최소 높이를 선택한다.
- 행 사이 Divider는 목록 전체 폭을 사용한다.
- 행 전체 탭과 trailing 보조 액션은 독립적인 44pt 이상 터치 영역을 가진다.

### Grouped surface

- 서로 관련된 입력 또는 편집 행을 하나의 `surface` 배경으로 묶는다.
- radius는 `16pt`, 테두리는 `divider` 색상 1pt를 사용한다.
- grouped surface 내부 행은 Divider로 나눈다.

### Status card

- 실시간 도착 정보처럼 각 항목이 독립적인 상태 단위일 때만 사용한다.
- `surface` 배경, radius `16pt`, divider 색상 1pt stroke를 사용한다.
- 콘텐츠 그림자는 사용하지 않는다.

홈 도착 카드에는 [남은 시간 표시 규칙](design-language.md#현재-탑승-지점)을 적용한다.

- `곧 도착`은 `arrivalValue` 한 덩어리로 표시한다. 분 단위일 때만 숫자에 `arrivalValue`, 단위 ‘분’에 `screenTitle`을 사용한다. 두 경우 모두 `brand` 색상이다.
- `곧 도착`과 1~3분은 bold, 4~10분은 regular, 11분 이상은 light로 표시한다.
- 노선 번호와 도착 시각 오른쪽에 남은 시간을 둔다. 글자 확대로 가로 공간이 부족하면 남은 시간 전체를 다음 줄 왼쪽에 배치하고 카드 높이를 늘린다.
- 스크린 리더도 노선 번호와 도착 시각에 이어 화면과 같은 ‘곧 도착’ 또는 ‘N분’을 읽는다.

### 라이브 도착 정보

- 잠금 화면에는 가장 먼저 도착할 차량의 노선과 분·초 카운트다운을 한 번만 표시한다. 후속 차량은 최대 두 대까지 작은 글자로 표시한다. iOS와 Android 표준 알림에서는 ‘160번 5분 · 600번 9분’처럼 한 줄에 모으고, Xiaomi 맞춤 카드에서는 오른쪽에 한 대씩 세로로 나열한다. 남은 시간은 초를 버린 정수 분으로 표시하고 60초 미만이면 ‘곧 도착’으로 바꾼다. 도착 예정 시각은 생략한다. 전체를 누르면 해당 지점의 홈으로 이동한다.
- 최초 조회한 세 대 안에서 도착 예정 시각이 지난 차량을 제외한다. 같은 노선의 다른 차량은 각각 유지한다. 다음 차량이 첫 차량의 자리에서 초 단위 표시를 이어받는다. 한 대만 남으면 후속 차량 영역을 숨긴다.
- iOS 잠금 화면은 `surface` 위에 좌우 16, 상하 14 여백을 둔다. 첫 줄의 왼쪽에는 버스 아이콘과 노선 번호(`title3` semibold), 오른쪽에는 고정폭 숫자 타이머(`title` semibold)를 둔다. 타이머는 어두운 배경에서 `brand`, 밝은 배경에서 `mintOnLight`(#007965)를 사용한다. 후속 차량은 8 아래에 `subheadline`과 보조색으로 표시한다. Dynamic Island는 확장 시 같은 순서로 표시하고 축소 시 첫 유효 노선과 초 단위 시간, 최소 크기에서는 버스 아이콘만 표시한다.
- Android 알림 제목은 첫 유효 차량의 노선 번호다. `setWhen`에 해당 차량의 예정 시각을 전달하고 시스템 카운트다운을 켠다. 두 대 이상일 때만 접힌 본문에 지점명을 제공한다. 펼치면 `Notification.BigTextStyle`로 후속 차량만 한 줄에 모은다. 시스템과 글자 크기에 따라 본문이 줄바꿈되거나 일부만 보일 수 있다.
- Android 16 이상에서 HyperIsland 정보를 넣은 알림은 표준 Live Update 승격을 동시에 요청하지 않는다. HyperIsland 정보를 넣지 못한 경우를 포함해 나머지 알림은 표준 승격을 요청한다. Android 16은 API 36.0과의 호환을 위해 `android.requestPromotedOngoing`을 사용하고 Android 17 이상은 `setRequestPromotedOngoing`을 호출한다.
- 상태 칩에서 남은 시간이 계속 줄어들도록 [고정 문구](https://developer.android.com/reference/android/app/Notification.Builder#setShortCriticalText(java.lang.String))를 지정하지 않는다. 첫 차량이 바뀌면 제목과 카운트다운 기준 시각을 함께 변경한다. 실제 승격 여부, 칩에 표시할 정보, 아이콘, 본문 노출, 접기, 색상과 불투명도는 OS가 결정한다.
- Xiaomi 계열 기기에서 포커스 알림 프로토콜과 표시 권한을 확인하면 기존 알림에 첫 유효 차량의 HyperIsland 정보를 추가한다. 기종별 실제 표시 여부와 형태는 OS가 결정한다. [최초 표시와 갱신 시 자동 펼침](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2131)은 모두 끈다. 큰 영역에는 버스 아이콘·노선 번호와 남은 시간, 작은 영역에는 버스 아이콘만 전달한다.
- Xiaomi 잠금 화면의 포커스 카드에서는 노선 번호 전체를 우선하고 버스 아이콘을 생략한다. 좌우 16dp, 상하 8dp 안쪽 여백을 제외한 너비를 기본 52:48로 나눈다. 왼쪽에서 첫 차량의 굵은 노선 번호(18sp)와 고정폭 숫자 타이머(20sp)를 가로로 묶는다. 타이머에는 밝은 배경에서 `mintOnLight`, 어두운 배경에서 `brand`를 쓴다.
- 처음 선택한 최대 세 차량의 번호에 ‘번’을 붙여 현재 글자 설정으로 폭을 측정한다. 하나라도 320dp 카드의 기본 노선 칸에 맞지 않으면 좌우를 44:56으로 나누고, 첫 차량의 노선 번호(최대 16sp) 아래 4dp에 타이머(최대 22sp)를 왼쪽 정렬한다. 같은 글자 설정에서는 차량이 줄어도 최초 배치와 타이머 시작 위치를 유지한다. 첫 차량 12dp, 후속 차량 11dp까지 줄여도 한 줄에 맞지 않는 노선은 ‘번’만 생략한다. 그래도 길면 줄바꿈하고 지선 번호를 포함한 노선 전체가 보이도록 줄임표를 사용하지 않는다.
- 오른쪽에는 높이 40dp의 세로 구분선과 후속 차량을 놓는다. 구분선은 `textSecondary`의 25%, 후속 차량은 `textSecondary`를 쓴다. 노선 번호는 최대 14sp로 왼쪽에, 남은 시간은 최대 15sp로 오른쪽에 정렬한다. 두 대면 위에서 아래로 도착순으로 읽고 한 대면 세로 중앙에 놓는다. 후속 차량이 없으면 구분선과 오른쪽 영역을 숨긴다. 별도 버튼은 두지 않는다.
- `miui.focus.param.custom`과 함께 `miui.focus.rv`와 `miui.focus.rvNight`에 라이트·다크용 `RemoteViews`를 전달한다. `Chronometer`는 섬과 같은 도착 시각을 기준으로 동작하며 초마다 알림을 다시 게시하지 않는다. 대체 표시를 위해 `miui.focus.param` 안의 `param_v2.highlightInfo`에도 버스 아이콘, 노선 번호, 카운트다운과 후속 요약을 유지한다. 기종과 OS 버전에 따라 배치가 달라질 수 있다.
- HyperIsland 카운트다운은 기기 현재 시각과 해당 차량의 절대 도착 예정 시각으로 계산하며, 다음 차량으로 전환할 때 노선과 타이머를 함께 바꾼다. [Xiaomi의 시간 단위와 크기 제한](https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2146)에 맞춰 세션 잔여 시간을 섬은 초, 포커스 알림은 분 단위로 올림한다. 프로토콜이나 권한을 확인할 수 없거나 추가 정보 생성에 실패하면 표준 알림을 유지한다.
- 조회 성공 후 10분과 마지막 표시 차량의 예정 시각 중 먼저 오는 시각에 종료한다. Android 알림의 자동 만료와 iOS Live Activity의 유효 기한에 같은 시각을 적용한다. 초 단위 표시는 시스템 타이머를 쓴다. 백그라운드 실행이 중지되면 다음 차량으로의 타이머 전환, ‘곧 도착’ 표시와 카드 제거가 지연될 수 있다. iOS의 시스템 타이머는 다시 그릴 때까지 0:00 또는 0분으로 멈출 수 있다. 만료된 Live Activity가 남아 있으면 종료 안내를 표시한다.

### Selectable card

- 독립적인 정보 단위를 다중 선택할 때만 사용한다.
- status card와 같은 `surface`, `16pt` radius, divider 색상 1pt stroke를 사용한다.
- 선택 상태는 `brand.opacity(0.08)` 배경과 trailing check circle로 표시하며, stroke 색상은 바꾸지 않는다.
- 현재 노선 선택 화면은 최소 폭 `96pt`, 최소 높이 `68pt`의 adaptive grid tile로 사용한다.
- 번호를 중앙에 두고 체크는 위·오른쪽에서 4만큼 띄운다. 실제 번호의 너비와 안쪽 여백을 기준으로 열 수를 정한다. 항목 수가 적어도 열 폭을 유지한다. 체크와 번호의 가로 영역이 겹치면 위아래 공간을 확보하며 선택 전후의 타일 크기는 같다.

### Primary button

- 높이 `56pt`, 좌우 화면 여백 `16pt`, radius `12pt`를 사용한다.
- 가장 중요한 완료 액션 한 개에만 brand 배경과 흰색 제목을 사용한다.
- 비활성 상태는 opacity `0.45`를 사용한다.

### Floating primary button

- 스크롤 콘텐츠 위에 overlay한다.
- 화면 하단과 좌우 safe area에서 `16pt` 이상 띄운다.
- 스크롤 콘텐츠에는 버튼 전체 높이와 하단 간격만큼 bottom inset을 둔다.
- primary button의 크기와 색상을 사용하고 floating elevation을 추가한다.

## Interaction states

### 단일 선택

- `brand.opacity(0.08)` 배경
- 왼쪽 전체 높이 `4pt` brand rail
- 제목을 `selectedRowTitle`로 강조
- 접근성 레이블에 선택 상태 포함
- rail은 목록의 실제 leading edge에 붙고, 텍스트만 `16pt` inset을 사용한다.

탑승 지점 목록의 현재 지점과 정류장 추가 화면의 임시 선택은 같은 단일 선택 문법을 사용한다. 정류장 선택 행은 같은 자리에서 즉시 확장되며 선택 직전의 요약 영역 높이와 배치를 유지한다.

### 다중 선택

- 선택 가능한 card에서는 brand 8% 배경과 trailing check circle로 포함 여부를 표시한다.
- selection rail은 사용하지 않는다.

### 지도와 목록 선택

- 지도 A/B/C 마커는 지도와 목록의 항목 대응 정보다.
- 실제 선택 상태는 지도와 목록이 하나의 selection state를 공유한다.
- 색상만을 유일한 선택 신호로 사용하지 않고 목록 rail과 제목 강조를 함께 제공한다.

### Pressed, disabled, destructive

- custom button은 pressed feedback을 제공한다.
- disabled는 opacity `0.45`와 interaction 비활성화를 함께 적용한다.
- 저장된 지점 삭제에는 공통 삭제 강조색, 접근성 destructive 역할과 확인창을 적용한다. 편집 중인 draft에서 정류장을 제거하는 동작은 화면별 명세를 따른다.

## Surface decision

| 질문 | Yes | No |
|---|---|---|
| 여러 항목을 빠르게 비교하거나 단일 선택하는가? | Flat list | 다음 질문 |
| 독립된 정보 단위를 다중 선택하는가? | Selectable card | 다음 질문 |
| 서로 의존하는 입력값을 한 덩어리로 편집하는가? | Grouped surface | 다음 질문 |
| 독립적인 실시간 상태 단위인가? | Status card | 기본 배경 위 콘텐츠 |

장식 목적으로 card를 사용하지 않는다.

## Screen templates

### StatusDashboard

- 루트 selector 또는 화면 정체성 control
- status card 목록
- floating utility actions
- loading, empty, error 상태

적용: 현재 탑승 지점 화면

### FlatEntityList

- navigation title과 add action
- flat list row와 full-width Divider
- 필요할 때 single selection
- trailing 보조 action
- empty 상태

적용: 탑승 지점 목록 화면

### FormEditor

- navigation save action
- 이름 입력
- 필요한 입력값에만 grouped surface
- 관계 엔티티는 flat list
- 추가 action
- 화면 하단 destructive action

적용: 탑승 지점 편집 화면

### MultiSelectList

- adaptive selectable tile grid
- trailing check 기반 multi selection 상태
- section header의 선택 개수
- 완료 action

적용: 버스 노선 선택 화면

### MapSingleSelect

- full-width 1:1 지도
- 지도 위 검색 overlay
- 지도와 연결된 flat list
- 즉시 반응하는 single selection 및 선택 행 확장
- 확장 행 내부의 full-width primary action

적용: 정류장 추가 화면

## 화면 명세 작성 형식

새 화면은 수치를 다시 정의하지 않고 아래 항목만 기록한다.

```md
## 화면 이름

Template: FlatEntityList
Entity: BoardingPoint
Row: title + route summary + trailing edit
Selection: single persistent
Primary action: navigation-bar add
States: loading, empty, error, content
Exceptions: none
```

## 예외 관리

- 예외는 화면 명세의 `Exceptions`에 이유와 적용 범위를 기록한다.
- 두 화면 이상에서 같은 예외가 필요하면 component 또는 token으로 승격한다.
- 시안에만 존재하고 문서화되지 않은 숫자는 구현 기준으로 사용하지 않는다.
- 공통 component 변경은 대표 화면 한 곳에서 먼저 검증한 뒤 다른 화면에 적용한다.

## 플랫폼 매핑

- iOS는 SwiftUI, Dynamic Type, VoiceOver와 최소 `44pt` 터치 영역을 기준으로 한다.
- Android는 Jetpack Compose, font scaling, TalkBack과 최소 `48dp` 터치 영역을 기준으로 한다.
- [기본 상단 바](#navigation-bar) 안의 앱 컨트롤과 입력 필드, 로딩 표시, 버튼, 아이콘, 확인창은 같은 시안으로 구현한다. 기본 컨트롤을 쓰더라도 크기·여백·색·내용·상태·액션 순서를 시안에 맞춘다. 시스템 뒤로 제스처나 키보드로도 화면의 대응 액션과 같은 결과에 도달해야 한다.
- 지도 예외는 지도 SDK가 그리는 바탕 지도와 SDK 자체 조작 요소에 한정한다. 앱이 그리는 마커, 검색창, 정류장 목록, 선택·스크롤·추가 동작은 두 플랫폼에서 일치시킨다.
- 동일한 디자인을 그리는 데 필요한 SwiftUI·Compose 타입, 접근성 API, 터치 판정 영역은 각 플랫폼에 맞게 구현한다. 아이콘의 방향·선 굵기·크기와 상태별 의미는 공통 시안에서 지정한다.

## 검수 체크리스트

1. raw spacing, font size, radius가 화면 코드에 새로 추가되지 않았는가?
2. flat list, grouped surface, status card 선택이 데이터 목적과 맞는가?
3. 선택 상태가 해당 selection pattern과 일치하는가?
4. 모든 interactive element가 플랫폼 최소 터치 영역(iOS 44pt, Android 48dp) 이상인가?
5. Dynamic Type에서 고정 높이 때문에 텍스트가 잘리지 않는가?
6. loading, empty, error, content 상태가 정의되어 있는가?
7. VoiceOver 레이블에 역할과 상태가 포함되는가?
8. 같은 데이터와 전환 순서를 사용했을 때 지도 밖 화면의 배치·문구·기본 컨트롤·액션 결과가 양 플랫폼에서 일치하는가?
