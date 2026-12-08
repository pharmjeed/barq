# CLAUDE.md — مشروع «برق»

المالك عبدالمجيد غير مبرمج ويتواصل **بالعربية فقط**. المؤلفة وصاحبة قرار المحتوى: أروى ناصر التركي.

## اقرأ قبل أي عمل
1. `docs/ENGINE-SPEC.md` — العقد الملزم (المحتوى، وأنواع الخطوات السبعة، وقواعد التقدم، والحفظ، والشاشات).
2. `docs/OWNER-DECISIONS.md` و`docs/DECISIONS-CLAUDE.md`.
3. `docs/foundation/` — حزمة التأسيس كما وردت، للقراءة فقط. ملفها `docs/foundation/CLAUDE.md` كُتب قبل قرار
   المالك O-02، فتقنية Unity فيه مستبدلة بسويفت وكوتلن.

## قواعد لا تُكسر
- لا ترفع أي لعبة أو مستوى إلى «معتمد»، ولا تعدّل `docs/foundation/data/approval-register.csv` إلا بقرار صريح من
  المؤلفة. المستويات `fixtureStatus: "draft"`.
- أي تغيير في المحتوى: شغّل `python -I tools/engine.py` حتى يطبع `errors 0`.
- أي تغيير في قواعد اللعب: غيّر `docs/ENGINE-SPEC.md` أولًا، ثم `tools/engine.py`، ثم سويفت، ثم كوتلن.
- لا إعلانات، ولا شبكة، ولا حسابات، ولا تحليلات، ولا روابط خارجية في وضع الطفل. لا بيانات أطفال في السجلات.
- لا تدّعِ اختبارًا على جهاز لم يُنفَّذ. اللقطات من المحاكي تُوصف بأنها من المحاكي.

## البناء (لا يوجد ماك ولا أدوات أندرويد محليًا)
- الآيفون: `.github/workflows/ios.yml` (بناء، واختبارات، ولقطات بحسب `ios/ci/routes.txt`). للمراجعة:
  `gh run download <id> -n ios-screens`.
- الأندرويد: `.github/workflows/android.yml` (بناء، واختبارات، ولقطات بحسب `android/ci/routes.txt`، ونسخة
  `android-latest`).
- تست فلايت: `gh workflow run testflight.yml`. يحتاج المتغيرات APPLE_TEAM_ID وASC_KEY_ID وASC_ISSUER_ID،
  والسرّ ASC_KEY_P8، وسجل تطبيق بالمعرّف `com.pharmjeed.barq` في App Store Connect.
- رسائل الإيداع بالعربية، ثم `git push`. الكود والتعليقات التقنية بالإنجليزية، ونصوص الواجهة بالعربية الفصحى.
