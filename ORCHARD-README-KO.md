# Orchard Native 0.1.0 (소스 개발판)

사용자가 제공한 iDroid-main 소스 기반 GPL-3.0-or-later 독립 포크입니다.
원본 프로젝트: https://github.com/tiann/iDroid
원본 설명 및 라이선스: UPSTREAM-README.md, LICENSE, TRADEMARKS.md.
원본의 ikernel, GPU 변환, Android 하드웨어 연결 코드를 유지했습니다.
Apple firmware, 앱, ROM, 인증 키는 이 패키지에 넣지 않았습니다.
Apple 소프트웨어의 사용은 Apple 라이선스와 관련 법률에 따릅니다.

## 변경 사항
- 독립 앱 ID dev.orchardnative.panel, JNI 및 Android 구성 일치, 원본 앱과 별도 설치.
- 처음 선택 macOS, 설정에서 iOS/iPadOS 등 다른 시스템을 직접 선택할 수 있음.
- 기존 자동/60/30 Hz에 120/90 Hz 상한 선택 추가. 화면과 GPU 실제 능력 및
  전력 제한을 따르며 90/120 FPS 실측이나 보장은 아님.
- 기존 GPU Metal→Vulkan, 터치/입력/스피커/카메라/DeX 경로 유지.
  OS 및 기기별 지원 범위는 원본의 KNOWN-ISSUES.md 참고.
- 자체 이름과 칩 아이콘, 부팅 화면, 한국어/영어 옵션.
- 원본 APK가 포크를 덮거나 잘못된 업데이트로 안내하지 않도록 독립 패키지 사용.

## APK 빌드
이 ZIP은 **소스 개발판**입니다. 완성 APK나 펌웨어가 아닙니다.
Mac의 Xcode 27 SDK에서 guest 실행 파일과 Metal 번들을 빌드한 후 Android 빌드
호스트에서 네이티브 엔진, Vulkan 라이브러리 및 APK를 빌드해야 합니다.
공식 upstream docs/building.md와 .github/workflows/apk.yml을 참고하십시오.
필요한 도구: macOS+Xcode 27, Android SDK 37 및 NDK 29, JDK, CMake/Ninja,
Go, Python, Rust, Mesa/LLVM 빌드 의존성. Windows에서는 Android 단계에 WSL2
Linux를 사용할 수 있으나 Xcode 단계는 Mac이 필요합니다.

1. macOS 동일 소스에서: bash BUILD-ORCHARD.sh guest
2. 생성된 build/ios/orchard-guest.tar를 동일 소스의 Android 빌드 호스트에 복사.
3. 환경변수 ANDROID_HOME, ANDROID_NDK 설정 후:
   bash BUILD-ORCHARD.sh android
4. 결과: build/apk/OrchardNative-0.1.0.apk
   자신의 서명키로 설치하고, 향후 버전에도 같은 키를 보관하세요.
   최초부터 원본 iDroid APK를 덮어쓸 수 없으며 별개 앱입니다.

빌드 단계는 원본 공개 빌드 프로세스를 바탕으로 작성했지만 이 환경에서는 Xcode
및 Android SDK 37/NDK 29가 없어 전체 소스 컴파일/기기 부팅을 검증하지 못했습니다.
macOS 설치, GPU 및 DeX, 카메라, 소리, 60+ FPS는 실제 기기에서 별도 검증 필요합니다.

공식 원본 앱(포크 아님): https://github.com/tiann/iDroid/releases/latest
공식 기기 조건(ARM64 LSE, 커널, GPU 등): https://idroid.run/devices/
공식 macOS(실험 단계) 기능 설명: https://idroid.run/docs/macos/

### 0.2.0 S22 Ultra 성능 프로필
- Snapdragon 8 Gen 1(SM8450) Galaxy S22 Ultra(SM-S908 계열)만 자동 감지합니다. Exynos/Xclipse 모델에는 적용하지 않습니다.
- 자동 드라이버 선택 시 Turnip 우선, 그래픽 설정 기본 목표 120Hz, iPhone 렌더링 2배율(기존 3배율 대비 4/9 픽셀), 성능 오버레이 기본 표시. 사용자 지정 설정은 우선 적용됩니다.
- 디스플레이 및 그래픽의 '120Hz 목표 적용' 항목은 Turnip 안전 모드, 2배율, 목표 120Hz 및 측정 FPS 오버레이를 한 번에 적용합니다. 다음 게스트 부팅부터 적용됩니다.
- 안드로이드 디스플레이, Vulkan 지원, 드라이버 안정성, 절전 모드, GPU 처리 속도 및 발열에 따른 제한은 유지됩니다. 120Hz 요청은 실제 120FPS 보장이 아닙니다.
- 기존 0.1.0 첫 APK는 일회용 서명키로 서명되었습니다. 새 버전과 서명 호환이 되지 않으므로 기존 앱과 데이터를 임의 삭제하지 마세요.

### 0.3.0 iPhone 탐색 및 그래픽 호환성
- Android 11 이상 iPhone 화면의 기본 하단 바: 왼쪽은 앱 전환기, 가운데 탭 또는 위로 쓸기는 홈, 가운데 길게 누르기는 앱 전환기, 오른쪽은 Orchard Native 설정. Android의 필수 제스처 구역과 겹치지 않도록 여백을 남깁니다. 탐색 및 입력 → iOS 홈바 항상 표시에서 끌 수 있습니다. 작은 화면(PiP)에서는 숨겨집니다.
- Turnip 아이콘·슬라이더 조각 및 검은 타일 문제에 iDroid의 Mesa 패치 적용. [tiann/iDroid #5785](https://github.com/tiann/iDroid/pull/5785). Adreno 7xx/8xx 대상이며 이 포크로 S22 Ultra 실기기 테스트는 하지 않았습니다.
- iCloud Drive 서비스의 폴더 잠금과 접근 권한 호환성 수정: [#5545](https://github.com/tiann/iDroid/pull/5545) 및 [#5556](https://github.com/tiann/iDroid/pull/5556)의 커널 변경 및 호스트 테스트를 이식했습니다. iOS 설정의 Apple 계정 인증 실패 [#2377](https://github.com/tiann/iDroid/issues/2377)는 별개의 미해결 문제입니다. 로그인 성공이나 Apple 기기 인증을 제공하지 않습니다.
- 설치: 최종 배포용 서명이 같은 0.2 APK 사용자용입니다. 첫 0.1 또는 GitHub 빌드 임시 서명과 호환되지 않습니다. 앱을 삭제하거나 저장 데이터를 지우지 마세요.

### 0.4.0 전화·셀룰러·마이크
- iPhone 하단 전화 버튼 또는 Android 홈에서 Orchard Native 아이콘을 길게 누른 뒤 전화 선택. 번호를 입력하면 Android 기본 전화 앱이 열립니다. 최종 발신, 수신, 통화 음성 및 유심 선택은 Android가 처리합니다. 자동 발신, 수신 전화 가로채기, 통화 녹음과 연락처 읽기는 없습니다.
- 전화 화면에서 현재 기본 연결을 확인하고 Android 인터넷 설정을 엽니다. 데이터 사용료가 발생할 수 있으며 Wi-Fi를 자동으로 끄지 않습니다. iPhone을 선택한 경우 전화 권한 허용 후 iOS 신호 표시를 켤 수 있습니다. iOS에 SIM을 직접 등록하는 기능이 아닙니다.
- 하단 마이크 버튼은 명시적으로 허용한 경우에만 iPhone의 마이크 입력을 연결합니다. iOS가 전면에서 실제로 입력을 요청할 때만 전달하며 전화 통화와 수신 벨이 울리는 동안에는 사용하지 않습니다. 카메라 오디오는 iOS 재시작 후 반영됩니다. 전화 화면의 별도 4초 테스트는 로컬 음량만 보여주며 음성을 저장하거나 iOS 권한을 켜지 않습니다.
