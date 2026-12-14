# Dash 공유 명세

이 디렉터리는 iOS와 Android가 공유하는 제품 동작, 데이터, API, 디자인 계약을 보관한다.

## Source of truth

- [Feature 계약](features.md)이 iOS와 Android의 기능 단위, 용어, 상태 소유권과 결과 전달 기준을 정의한다.
- 두 앱은 동일한 디자인과 동작을 제공한다. 지도 SDK가 직접 그리는 지도와 자체 조작 요소, 표준 상단 바가 결정하는 높이·여백·제목 서체·뒤로 가기와 화면 전환은 플랫폼 기본값을 따른다. 앱이 그리는 검색창과 지도 마커, 상단 바의 탑승 지점 선택기와 앱 액션에는 [공통 디자인 시스템](design/design-system.md)을 적용한다. 선택 정책·저장 의미·오류 처리는 모든 화면에서 일치시킨다.

## 문서 구조

1. [탑승 지점 MVP](product/boarding-point-mvp.md): 현재 구현된 화면과 사용자 흐름
2. [탑승 지점 저장 계약](data/boarding-point-configuration.md): 영속 데이터의 의미와 제약
3. [API 명세와 클라이언트 계약](api/README.md): 공공 API와 결합·실패 처리
4. [디자인 시스템](design/design-system.md): 공통 시각 문법과 플랫폼 매핑
5. [탑승 지점 디자인 언어](design/design-language.md): 화면별 정보 구조와 선택 표현

`design/boarding-point-mockups/`의 `-v2` 이미지는 방향을 설명하는 참고 자료다. 실제 동작과 세부 상태는 공유 명세를 따른다.

## 외부 기획 자료

전체 서비스 기획은 [Project](https://app.notion.com/p/Project-392b093902d180da9307d6170d5a90c8)에서 관리한다.
