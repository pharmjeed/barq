# 09 — نظام التصميم والهوية

> برق | مسودة تأسيس المنتج 0.1 — 8 ديسمبر 2026. المقترحات لا تعني اعتماد المؤلفة.

## المرجع الأساسي
راجع [دليل الشخصيات](../source/characters/README.md) و[الدليل المصور](../source/characters/Visual_Guide.pdf) و[المعايير البصرية](../source/characters/Visual_Standards.pdf). لا يُعاد رسم شخصية أو استبدال الإكسسوارات المختلف عليها بلا اعتماد. الجسم والملامح والنسب واللون ثابتة؛ الدراسات الحديثة مراجعة وليست أصول إنتاج نهائية.

## رموز مقترحة للواجهة (ليست ألوان الشخصيات الرسمية)
| Token | القيمة | الاستخدام |
|---|---|---|
| surface | #FFF8E7 | خلفية لوحة الوالد/عناصر دافئة |
| ink | #243047 | نص داكن |
| accent | #C88912 | حواف شرارة وعلامات التركيز |
| accent-light | #FFE5A2 | خلفيات اختيار |
| action | #276B85 | زر أساسي بتباين واضح |
| success | #27764A | حالة إنجاز مع رمز |
| info | #415B8A | تلميح |
| neutral | #696E78 | ثانوي |
| danger | #A63D42 | حذف فقط في منطقة الوالد |

خط عربي واضح مثل Noto Sans Arabic أو خط مرخص بديل، أحجام الطفل حسب المسافة: عناوين 26–34، النص المساند 18–22، الوالد 16–18 (مقترحات تُراجع على الجهاز). مساحة 4/8/12/16/24؛ نصف قطر 16–24 للبطاقات؛ حدود واضحة بدل ظلال كثيرة. لا تستخدم لون النص الفاتح فوق الذهب دون اختبار التباين.

## المكونات وحالاتها
- Button: default/pressed/disabled/focus، صوت نقرة لطيف قابل للكتم.
- WorldNode: locked/available/in-progress/complete، شكل وقفل أو نجمة لا لون فقط.
- GameTile: صورة + صوت عنوان + حالة. LevelDot: أرقام أو أيقونات + حالة.
- Draggable: idle/selected/dragging/placed/rejected، توهج حول العنصر لا حول كل العالم.
- DropZone: empty/valid/invalid/occupied؛ إذا لا يصلح الموضع يبقى أثر المحاولة واضحًا ثم يمكن التصحيح.
- Spark/Fragment: dim/earned/replay، لا احتفال مضاعف.
- HintPanel / PausePanel / ParentGate / ProfileCard / ProgressSummary / EmptyState / ErrorState.

## الصوت والحركة
توهج برق خافت/متوسط/قوي كما في المصدر؛ احتفال 1–3 ثوان مقترح وقابل للتجاوز. لا وميض سريع؛ الصوت لا يطغى على التعليمات، ولا يجبر الطفل على رفع مستوى الجهاز. عوالم مصغرة ناعمة وإضاءة واضحة. مفردات كل رحلة تتميز بالبيئة لا بتغيير هوية الأصدقاء.

## أصول الشخصيات
- [Barq](../source/characters/Barq/identity.txt): [مرجع 3D](../source/characters/Barq/model_3d.jpg)، [دراسة 2D](../source/characters/Barq/model_2d.png)، [رسم خطي](../source/characters/Barq/linework.png).
- [Judhur](../source/characters/Judhur/identity.txt): [مرجع 3D](../source/characters/Judhur/model_3d.jpg)، [دراسة 2D](../source/characters/Judhur/model_2d.png)، [رسم خطي](../source/characters/Judhur/linework.png).
- [Lamah](../source/characters/Lamah/identity.txt): [مرجع 3D](../source/characters/Lamah/model_3d.jpg)، [دراسة 2D](../source/characters/Lamah/model_2d.png)، [رسم خطي](../source/characters/Lamah/linework.png).
- [Layla](../source/characters/Layla/identity.txt): [مرجع 3D](../source/characters/Layla/model_3d.jpg)، [دراسة 2D](../source/characters/Layla/model_2d.png)، [رسم خطي](../source/characters/Layla/linework.png).
- [Nabd](../source/characters/Nabd/identity.txt): [مرجع 3D](../source/characters/Nabd/model_3d.jpg)، [دراسة 2D](../source/characters/Nabd/model_2d.png)، [رسم خطي](../source/characters/Nabd/linework.png).
- [Reesha](../source/characters/Reesha/identity.txt): [مرجع 3D](../source/characters/Reesha/model_3d.jpg)، [دراسة 2D](../source/characters/Reesha/model_2d.png)، [رسم خطي](../source/characters/Reesha/linework.png).
- [Saif](../source/characters/Saif/identity.txt): [مرجع 3D](../source/characters/Saif/model_3d.jpg)، [دراسة 2D](../source/characters/Saif/model_2d.png)، [رسم خطي](../source/characters/Saif/linework.png).
- [Tayf](../source/characters/Tayf/identity.txt): [مرجع 3D](../source/characters/Tayf/model_3d.jpg)، [دراسة 2D](../source/characters/Tayf/model_2d.png)، [رسم خطي](../source/characters/Tayf/linework.png).
- [Uqdah](../source/characters/Uqdah/identity.txt): [مرجع 3D](../source/characters/Uqdah/model_3d.jpg)، [دراسة 2D](../source/characters/Uqdah/model_2d.png)، [رسم خطي](../source/characters/Uqdah/linework.png).
- [Wamdah](../source/characters/Wamdah/identity.txt): [مرجع 3D](../source/characters/Wamdah/model_3d.jpg)، [دراسة 2D](../source/characters/Wamdah/model_2d.png)، [رسم خطي](../source/characters/Wamdah/linework.png).
