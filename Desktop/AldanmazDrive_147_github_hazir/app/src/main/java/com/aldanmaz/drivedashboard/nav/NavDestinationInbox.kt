package com.aldanmaz.drivedashboard.nav

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Uygulama dışından (Google/Yandex Haritalar paylaşımı, geo: bağlantısı) gelen hedefi
 * 3D navigasyon haritasına iletir.
 *
 * - Hedef önce kalıcı olarak yazılır; 3D harita henüz hiç açılmadıysa ilk açılışta geri yüklenir.
 * - [pending], harita ViewModel'i zaten canlıysa hedefi anında ona verir.
 * - [open3DRequest] artık [offer] tarafından artırılmaz (3D harita kendiliğinden açılmaz).
 */
object NavDestinationInbox {

    val pending = MutableStateFlow<PlaceResult?>(null)

    val open3DRequest = MutableStateFlow(0)

    /** Sürüş ekranının en son işlediği [open3DRequest] değeri; panel her girişte yeniden açılmasın diye. */
    @Volatile
    var handledOpen3DRequest: Int = 0

    fun offer(context: Context, place: PlaceResult) {
        NavViewModel.writeDestination(
            context.applicationContext.getSharedPreferences(NavViewModel.PREFS_NAME, Context.MODE_PRIVATE),
            place
        )
        // 3D harita kendiliğinden açılmaz; hedef yüklenir, kullanıcı 3D harita ikonundan açar.
        pending.value = place
    }
}
