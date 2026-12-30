# 이야기보따리

질문을 듣고 말로 답하면, 살아온 이야기가 목소리로 남는 웹앱입니다.

- 녹음은 쓰는 사람의 휴대폰 안(브라우저 저장소)에만 저장됩니다. 서버로 보내지 않습니다.
- 질문은 `index.html`의 `QUESTIONS` 목록에서 고칩니다.
- 녹음은 주소마다 따로 저장됩니다. 주소를 바꾸면 전에 녹음한 이야기가 보이지 않습니다.

## 안드로이드 설치용 앱 (`android/`)

- 화면은 위의 `index.html`을 그대로 씁니다. "카톡으로 보내기"를 누르면 앱 고르는 창 없이 카카오톡이 열립니다.
- 만들기: `STORY_KEYSTORE`, `STORY_KEYSTORE_PASSWORD`를 정하고 `cd android && gradle assembleRelease`
- 고칠 때마다 `app/build.gradle`의 `versionCode`를 올리고, **같은 서명 열쇠**를 써야 덮어 설치됩니다. 열쇠가 다르면 앱을 지웠다 깔아야 해서 녹음이 사라집니다. 열쇠는 이 저장소에 올리지 않습니다.
- 설치 화면: `app/index.html`, 설치 파일: `app/story.apk`
