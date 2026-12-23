package app.wird

import android.app.Application
import android.os.Looper
import app.wird.data.ActEntity
import app.wird.domain.ActKind
import app.wird.domain.Trust
import app.wird.ui.WirdViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** العدّاد يُبقي آخر عدد في الذاكرة فوق القاعدة. حذف جلسة أو تصحيحها لا بد أن يظهر، وألا تُرجعه النقرة التالية. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CounterOverlayTest {
    private fun waitFor(what: () -> String, ok: () -> Boolean) {
        val until = System.currentTimeMillis() + 20_000
        while (!ok()) {
            assertTrue(what(), System.currentTimeMillis() < until)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    @Test
    fun deletedAndFixedSittingsStayThatWay() {
        val vm = WirdViewModel(RuntimeEnvironment.getApplication() as Application)
        val scope = CoroutineScope(Dispatchers.Default)
        scope.launch { vm.state.collect {} }
        waitFor({ "ready" }) { vm.state.value.ready }
        fun total() = vm.state.value.isgToday.count
        val say = { "العدد ${total()}، والدفتر ${vm.state.value.acts}" }
        repeat(30) { vm.isgTap(null, 1) }
        vm.isgFlush()
        val a = ActEntity(
            day = vm.state.value.todayKey, kind = ActKind.ISTIGHFAR.key, startAt = 1_000, endAt = 31_000,
            activeSec = 30, amount = 30, trust = Trust.MEASURED.key,
        )
        vm.saveAct(a)
        waitFor(say) { total() == 30 && vm.state.value.acts.size == 1 }
        vm.fixAct(a, 20)
        waitFor(say) { total() == 20 && vm.state.value.acts.single().amount == 20 }
        vm.isgTap(null, 1)
        waitFor(say) { total() == 21 }
        vm.deleteAct(a)
        waitFor(say) { total() == 1 && vm.state.value.acts.isEmpty() }
        vm.isgTap(null, 1)
        waitFor(say) { total() == 2 }
        scope.cancel()
    }
}
