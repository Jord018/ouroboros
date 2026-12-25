package notifai

import android.app.Notification
import android.content.Context
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** จุดต่อเดียวที่แอปต้องเรียก: NotificationAi.classify(context, sbn) */
object NotificationAi {
    @Volatile private var cached: NotificationClassifier? = null

    /** โหลดโมเดลจาก assets ครั้งเดียว ส่งกฎเดิมของแอปเข้ามาแทน KeywordRules ได้ในการเรียกครั้งแรก */
    fun classifier(
        context: Context,
        fallback: (String, String) -> Label = KeywordRules::classify,
    ): NotificationClassifier = cached ?: synchronized(this) {
        cached ?: NotificationClassifier(
            NotificationModel.load(context.applicationContext.assets.open("notif_model.bin")), fallback,
        ).also { cached = it }
    }

    /**
     * คืน null เมื่อไม่ควรจัดประเภท (แจ้งเตือนค้าง, สรุปกลุ่ม, ของแอปเราเอง, ไม่มีข้อความ)
     * workPackages/workPeople คือรายชื่อที่ผู้ใช้ตั้งเอง มีผลเหนือ AI เสมอ
     */
    fun classify(
        context: Context,
        sbn: StatusBarNotification,
        workPackages: Set<String> = emptySet(),
        workPeople: Set<String> = emptySet(),
    ): Result? {
        val n = sbn.notification ?: return null
        if (sbn.packageName == context.packageName || sbn.isOngoing) return null
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val (title, text) = readText(n.extras) ?: return null
        if (sbn.packageName in workPackages || workPeople.any { it.isNotBlank() && title.contains(it, ignoreCase = true) }) {
            return Result(Label.WORK, 1.0, Source.USER_RULE)
        }
        return classifier(context).classify(title, text)
    }

    /** ใช้ข้อความล่าสุดของแชต ถ้าไม่มีจึงใช้ข้อความเต็มหรือข้อความย่อ */
    internal fun readText(extras: Bundle?): Pair<String, String>? {
        extras ?: return null
        val title = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE))?.toString().orEmpty()
        @Suppress("DEPRECATION")
        val lastMessage = (extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle)
            ?.getCharSequence("text")
        val text = listOf(
            lastMessage,
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_TEXT),
        ).firstOrNull { !it.isNullOrBlank() }?.toString() ?: return null
        return title to text
    }
}

/**
 * ใช้เมื่อแอปยังไม่มี NotificationListenerService ของตัวเอง
 * ถ้ามีแล้ว ไม่ต้องใช้คลาสนี้ ให้เรียก NotificationAi.classify(this, sbn) ใน onNotificationPosted เดิม
 * ข้อความอยู่ในตัวแปรระหว่างคำนวณเท่านั้น ห้าม Log หรือเขียนลง Room
 */
class AiNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val result = NotificationAi.classify(this, sbn) ?: return
        listener?.invoke(sbn.packageName, result)
    }

    companion object {
        /** รับแค่ชื่อแพ็กเกจกับผล ไม่มีข้อความดิบ ถูกเรียกบน main thread */
        @Volatile var listener: ((packageName: String, result: Result) -> Unit)? = null
    }
}
