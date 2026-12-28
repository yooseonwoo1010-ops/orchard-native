# 맥 없는 Windows 사용자의 Orchard Native APK 클라우드 빌드
GitHub Actions에 Xcode 27.2를 제공하는 표준 xcode-27 Apple Silicon 실행기와
ubuntu-24.04 Android 빌드 실행기를 연결했습니다. 실제 앱 빌드가 완료되면
GitHub Actions 실행 결과의 Artifacts에 OrchardNative-0.1.0-build-N.zip이
생성됩니다(안에는 APK, SHA-256, 서명 검증 결과). GitHub Actions에서 실행은 아직 검증하지 못했습니다.

1. GitHub 계정에 로그인하고 새 저장소를 만듭니다. GPL 소스 공개가 괜찮으면 공개 저장소의
   일반 실행기는 무료입니다. 비공개 저장소는 제공되는 무료 한도를 확인하고 유료 사용을
   허용하지 않는 예산을 설정합니다.
2. 압축을 풀어 폴더 *내용 전체*를 저장소 루트에 올립니다. .github 폴더도 포함합니다.
   원래 iDroid 워크플로우는 docs/upstream-workflows에 보존했으며 실행되지 않습니다.
3. Actions > Build Orchard Native APK > Run workflow를 누릅니다.
   macOS 단계는 guest와 Metal 번들을, Linux 단계는 Android용 엔진과 GPU/SDK
   구성을 빌드한 뒤 APK를 검사합니다. 첫 빌드는 빌드 의존성 때문에 오래 걸릴 수 있습니다.
4. 실행 성공 후 Artifacts에서 OrchardNative-0.1.0-build-N을 다운로드하고
   압축을 풀어서 APK를 설치합니다. 실제 iOS/macOS 부팅과 60FPS는 기기 테스트가 필요합니다.

서명: 저장소의 Actions secret ORCHARD_ANDROID_KEYSTORE를 소유자가 제공하면
같은 키로 업데이트 APK를 생성합니다. 없으면 실행마다 새 테스트 키가 생성되어
다음 APK가 기존 설치본을 업데이트하지 못할 수 있습니다. 개인 서명키나
토큰은 공개 저장소·채팅에 올리지 마세요. Apple firmware는 이 저장소와 빌드에
포함하지 않습니다. 원본 upstream: https://github.com/tiann/iDroid
실행기 문서: https://docs.github.com/en/actions/reference/runners/github-hosted-runners
