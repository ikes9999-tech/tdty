# Tdty Reader (Android)

텍스트 소설/만화 열람에 특화된 **네이티브 Android 앱(Compose)** 프로젝트입니다.

## 구현된 기능

- 전체 파일 접근 권한 유도 (`MANAGE_EXTERNAL_STORAGE` 설정 페이지 이동)
- 기본 미디어/저장소 권한 요청
- 로컬 파일 브라우저 (폴더 탐색, 텍스트/이미지/ZIP/CBZ 분기)
- 텍스트 리더
  - 단어 찾기
  - 찾은 단어 이전/다음 이동
  - 페이지 이동 슬라이더
  - 글자 크기 조절
  - 줄 간격(공백) 조절
- 만화 리더
  - 이미지 폴더 자동 인식
  - ZIP/CBZ 압축 만화 자동 해제 후 페이지 표시
  - 좌우 페이지 스와이프
  - 본문 중심 UI(탭 시 최소 컨트롤만 표시)
- PDF/EPUB 안내 화면 및 외부 앱 열기
- 네이버 시리즈 검색 진입 버튼(외부 링크)

## 빌드 요구사항

- **JDK 17**
- Android SDK / Build-Tools

## 빌드

```bash
gradle :app:assembleDebug
```
