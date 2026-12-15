# Dash 컴포넌트 카탈로그

탑승 지점 관련 다섯 화면에서 사용하는 구현을 정리했다. 아래의 공통 명칭은 [디자인 시스템](design-system.md)의 역할을 가리킨다. 코드 이름은 각 플랫폼에서 현재 호출 가능한 심벌 또는 해당 화면 안의 구현 위치다. ‘공용’은 디자인 시스템의 구현을, ‘화면 전용’은 해당 화면 안에서 조립한 구현을 뜻한다.

## 화면별 사용처

| 화면 | iOS | Android | 검수할 상태 |
|---|---|---|---|
| 현재 탑승 지점 | [CurrentBoardingPointView](../../app-ios/DashFeature/DashFeature/Features/CurrentBoardingPoint/CurrentBoardingPointView.swift) | [CurrentBoardingPointScreen](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/currentboardingpoint/CurrentBoardingPointScreen.kt) | 구성 로딩, 빈 지점, 노선 없음, 도착 없음, 도착 목록, 오류·재시도, 새로고침 중 |
| 탑승 지점 목록 | [BoardingPointsView](../../app-ios/DashFeature/DashFeature/Features/BoardingPoints/BoardingPointsView.swift) | [BoardingPointsScreen](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/boardingpoints/BoardingPointsScreen.kt) | 빈 목록, 현재 지점, 미선택 지점, 편집·삭제, 마지막 지점 삭제 불가 |
| 탑승 지점 편집 | [EditBoardingPointView](../../app-ios/DashFeature/DashFeature/Features/EditBoardingPoint/EditBoardingPointView.swift) | [EditBoardingPointScreen](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/editboardingpoint/EditBoardingPointScreen.kt) | 이름 입력, 저장 가능·불가, 정류장·노선 요약, 정류장 추가·제거, 삭제 확인 |
| 정류장 추가 | [AddBusStopView](../../app-ios/DashFeature/DashFeature/Features/AddBusStop/AddBusStopView.swift) | [AddBusStopScreen](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/addbusstop/AddBusStopScreen.kt) | 지도 검색, 조회 중, 검색 결과 없음, 임시 선택, 선택 행 확장, 경유 노선 조회·재시도·추가 |
| 노선 선택 | [SelectBusRoutesView](../../app-ios/DashFeature/DashFeature/Features/SelectBusRoutes/SelectBusRoutesView.swift) | [SelectBusRoutesScreen](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/selectbusroutes/SelectBusRoutesScreen.kt) | 조회 중, 오류·재시도, 빈 목록, 선택·해제, 선택 개수, 완료 가능·불가 |

## 공통 명칭과 실제 구현

공통 화면 컨트롤은 [ScreenControls.swift](../../app-ios/DashFeature/DashFeature/DesignSystem/ScreenControls.swift)와 [ScreenControls.kt](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/ScreenControls.kt)에 있다. Android 아이콘은 [DashIcon.kt](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/DashIcon.kt)에서 정의한다. iOS 목록·선택 컴포넌트는 [Components.swift](../../app-ios/DashFeature/DashFeature/DesignSystem/Components.swift)에 있다. Android의 공용 선택 컴포넌트는 [Selection.kt](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/Selection.kt)에 있다.

| 공통 명칭 | SwiftUI 실사용 | Compose 실사용 | 적용 범위와 재사용 판단 |
|---|---|---|---|
| 홈 상단 바 | `dashHomeBar`에서 `ToolbarItem`에 `CurrentBoardingPointNavigationTitleView`와 `CurrentBoardingPointNavigationTrailingView` 배치 | `HomeNavigationBar`에서 `DashHomeBar` 사용. 내부는 `TopAppBar`와 `DashDivider` | 배경·그림자 없는 지점 선택기(민트색 원·흰 위치 화살표, 지점명, chevron), 편집·목록 액션, 시스템 상태 표시줄과의 간격 |
| 상세 상단 바 | `NavigationStack`의 `dashDetailBar`에서 inline 제목과 필요한 우측 `ToolbarItem` 사용 | `DashScreenBar`의 `CenterAlignedTopAppBar`와 `DashDivider` | 기본 뒤로 가기와 제스처, 제목과 우측 액션, [상단 바 기준](design-system.md#navigation-bar)에 따른 경계 표시 |
| 홈 지점 선택기 눌림 | `DashSelectorButtonStyle`에서 `configuration.isPressed`와 `r.opacity.pressed` 사용 | `Modifier.dashSelectorClickable`에서 `MutableInteractionSource`와 `DashOpacity.Pressed` 사용 | 누르는 동안만 전체 80%, 해제·취소·비활성 시 복원. 버튼 역할과 키보드 포커스 확인 |
| 탑승 지점 이름표 메뉴 | `CurrentBoardingPointView`의 [DashBoardingPointMenu](../../app-ios/DashFeature/DashFeature/DesignSystem/DashBoardingPointMenu.swift) | `CurrentBoardingPointScreen`의 [DashBoardingPointMenu](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/DashBoardingPointMenu.kt) | [이름표 메뉴 기준](design-system.md#탑승-지점-이름표-메뉴)에 따라 펼침·닫힘, 순차 등장, 현재 지점 강조, 배경 탭, 긴 목록 스크롤, 동작 줄이기를 검수한다. |
| 홈 목록 간격 | `CurrentBoardingPointView`, `BoardingPointView`에서 `r.dimen.spacingMedium`, `r.dimen.spacingSmall` 사용 | `ArrivalList`에서 `DashSpacing.Medium`, `DashSpacing.Small` 사용 | 기본·확대 글자 모두 상단 바 아래 첫 카드까지 16, 카드 사이 12 |
| 구분선 | `DashListDivider` | `DashDivider` | 홈과 상세 상단 바 바로 아래 한 줄, 목록 항목 사이에 한 줄씩 표시한다. |
| 아이콘 | `DashIcon`, 뒤로 가기는 시스템 버튼 | `DashIcon`, `DashIconButton` | 위치·편집·목록·삭제·새로고침 및 뒤로 가기 |
| 삭제 확인 | `DashActionDialog` | `DashActionDialog` | 목록·편집에서 삭제 대상 확인, 취소·삭제 |
| 로딩·조회 결과 | `DashLoadingIndicator`, `DashRouteStateView` | `DashLoadingIndicator`, 노선 선택 화면의 `DashRouteStateView` | 노선 선택의 로딩·오류·빈 결과에는 선택 개수를 숨긴다. 정류장 추가에서 경유 노선 조회 성공 0건은 추가 가능하고 실패 시 재시도한다. |
| 평면 목록 행·단일 선택 | `BoardingPointRowView`, `EditBoardingPointView.busStopRow`, `AddBusStopView.stopRow`에서 `DashFlatListRow`와 `DashRowSummary` 사용 | `BoardingPointRow`, `BusStopRow`, `StopRow`에서 `DashFlatListRow` 사용 | 편집 행은 이동, 지점 목록은 지속 선택, 정류장 검색은 임시 선택과 상세 펼침. 편집·삭제·추가 액션은 요약 행과 별도로 조작한다. |
| 섹션 제목 | `DashSectionHeader` | `DashSectionHeader` | 편집의 정류장·노선 수와 노선 선택의 선택 개수를 오른쪽에 보조색으로 표시한다. |
| 상태 카드·표면 | 홈의 [UpcomingBusView](../../app-ios/DashFeature/DashFeature/Features/CurrentBoardingPoint/Subviews/UpcomingBusView.swift)가 공용 `DashStatusCard` 사용. 내부 표면 `DashGroupedSurface`는 타일도 사용 | 홈의 화면 전용 `ArrivalCard` | 각 버스의 도착 정보 단위. 도착 데이터는 화면이 소유하고 외곽선·표면은 공통 규칙 적용 |
| 다중 선택 타일 | `SelectBusRoutesView`의 `DashTileGrid`와 `DashSelectableTile` | `SelectBusRoutesScreen`의 `GridCells.Adaptive`, `dashTileMinWidth`와 `DashSelectableTile` | 실제 노선 번호의 폭으로 열 수를 정한다. 선택 여부와 관계없이 번호를 가운데 두고 선택 시 우상단에 체크를 표시한다. |
| 주요 버튼 | `AddBusStopView.addButton`에 공용 `DashPrimaryButtonStyle` 적용 | `SelectedStopDetails`에서 Material `Button` 직접 구성 | 선택한 정류장 추가. 두 플랫폼 모두 선택 행 내부에서 실행 |
| 지도 검색·정류장 마커 | `AddBusStopView.searchField`, `marker(for:letter:compact:)`, `r.color.stopMarker(selected:)` | 화면 전용 `SearchField`, `StopMarker`, `ColorScheme.stopMarkerColors` | 지도·행의 문자를 같은 [마커 색 조합](design-system.md#정류장-마커)으로 표시한다. 지도 검색이라는 용도가 한 화면에 한정되어 있어 현재는 화면 전용 유지 |
| 홈 유틸리티 | `CurrentBoardingPointView.locationButton`, `refreshButton` | 화면 전용 `FloatingUtilities` 아래 `UtilityButton` 재사용 | 위치·새로고침·비활성 상태. 다른 화면에서 같은 용도가 생길 때 범위를 재평가 |
| [라이브 도착 정보](design-system.md#라이브-도착-정보) | [DashLiveArrivalsWidget](../../app-ios/DashLiveArrivals/DashLiveArrivalsWidget.swift)의 `ActivityConfiguration`, `DashLiveArrivalsCard`, `RouteTitle`, `FollowingArrivals`, `DynamicIsland` | [dashLiveArrivalsNotification](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/DashLiveArrivalsNotification.kt)의 표준 카운트다운과 `Notification.BigTextStyle` | 잠금 화면과 상태 칩, 첫 차량 전환, 후속 차량 한 줄, 한 대일 때 본문 제거, 동일 노선 여러 대, 만료와 탭 동작을 검수한다. |
| Xiaomi HyperIsland | 해당 없음 | [Notification.Builder.dashHyperIsland](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/DashHyperIsland.kt)의 `param_island`와 대체 표시용 `highlightInfo` | 프로토콜·권한 확인과 표준 알림 유지, 큰 영역의 첫 차량 번호와 카운트다운, 작은 영역의 아이콘, 자동 펼침 방지를 확인한다. |
| Xiaomi 잠금 화면 포커스 카드 | 해당 없음 | [focusLayout·focusCard](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/DashHyperIsland.kt)의 라이트·다크 `RemoteViews`, [기본 배치](../../app-android/app/src/main/res/layout/dash_focus_card.xml), [긴 번호 배치](../../app-android/app/src/main/res/layout/dash_focus_card_long.xml), [후속 차량](../../app-android/app/src/main/res/layout/dash_focus_following.xml), [공통 스타일](../../app-android/app/src/main/res/values/dash_focus_card.xml) | 세 대에서 한 대로 줄어도 최초 배치와 타이머 시작 위치를 유지하는지 확인한다. 320dp·글자 1.3배에서 긴 지선 번호와 ‘곧 도착’이 겹치거나 잘리지 않는지, 폭이 부족하면 ‘번’만 생략하는지 검수한다. 후속 한 대면 세로 중앙, 없으면 구분선과 영역을 숨긴다. 카드에서만 버스 아이콘을 생략하고 섬의 아이콘과 첫 차량 정보는 유지한다. |
| 의미 기반 글자 크기 | [r.font](../../app-ios/DashFeature/DashFeature/ResourcesCatalog.swift)의 Dynamic Type 텍스트 스타일과 `DashRowSummary`의 `@ScaledMetric` | [DashType](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/theme/Type.kt)의 `RowTitle`, `Metadata`, `Body`, `SectionTitle`, `DashType.ArrivalRoute`와 `Selection.kt`의 `TileNumber`, `8.sp.toDp()` | 글자와 문구 간격은 함께 확대한다. 좌우·상하 외곽 여백과 선택 표시선 두께는 유지한다. |
| 공통 최소 높이 | `r.dimen.arrivalCardMinHeight`, `editStopRowMinHeight`, `dialogMinHeight` | [DashSize](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/ScreenControls.kt)의 `ArrivalCardMinHeight`, `EditStopRowMinHeight`, `DialogMinHeight` | 도착 카드·편집 정류장 행·삭제 확인창의 최소 높이를 맞추고 내용이 길어지면 세로로 확장한다. |
| 오버레이 그림자 | `r.opacity`, `r.dimen` | [DashShadow](../../app-android/app/src/main/java/dev/utrpanic/dash/ui/components/ScreenControls.kt)의 `Search`, `Utility` | 지도 검색창과 하단 위치·새로고침 버튼에 해당 색상과 반경·오프셋을 적용한다. |

## 확대 및 선택 검수 기준

- 단일 선택 행은 제목과 보조 문구를 한 묶음으로 세로 중앙에 둔다. 선택 시 제목 굵기·배경·표시선과 접근성 선택 상태가 함께 바뀌어야 한다.
- 노선 수가 적어도 같은 폭의 격자를 유지한다. 390pt/dp 폭에서 짧은 번호와 네 자리 번호를 섞어 기본 크기와 확대 상태를 비교한다. 번호가 들어가는 동안 열 수를 유지하며 체크 표시가 글자에 닿지 않아야 한다.
- 큰 글씨에서 긴 지점명과 정류장명은 줄바꿈을 허용한다. 홈의 도착 정보가 한 줄에 들어가지 않으면 다음 줄에 배치한다.
- 홈의 `UpcomingBusView`와 `ArrivalCard`는 0·59초에 ‘곧 도착’, 60·119초에 ‘1분’을 표시하는지 확인한다. 기본·확대 글자에서 [남은 시간의 굵기와 배치](design-system.md#status-card), VoiceOver·TalkBack의 낭독을 비교한다.

## 공용화와 검수

1. 화면 설계에서 위 표의 기존 심벌과 필요한 상태를 먼저 지정한다. 새로운 상태가 공용 구현으로 표현 가능한지 확인하고, 두 화면 이상에서 같은 예외가 필요하면 컴포넌트나 토큰으로 승격한다. 새 심벌은 승인 전에는 **후보명**으로 표시한다.
2. 승인된 신규·확장 컴포넌트는 대표 화면에서 구현하고 두 플랫폼의 실제 심벌·소스·호출 위치·지원 상태를 이 표에 반영한다. 전용 구현을 유지하는 경우 화면 명세의 `Exceptions`에 이유와 범위를 남긴다.
3. 대표 화면을 [모드별 검수 기준](design-system.md#모드별-검수)에 따라 라이트·다크에서 비교한다. 긴 지점명·노선 번호, 선택 전후, 오류·빈 상태를 포함한다. VoiceOver·TalkBack으로 선택 상태, 별도 편집·삭제 액션, 비활성 액션을 확인한다. 시안과 실제 캡처를 대조하고 코드에서 지정한 심벌의 호출도 확인한다.
