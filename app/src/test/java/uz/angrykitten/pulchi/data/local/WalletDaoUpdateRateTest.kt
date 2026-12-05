package uz.angrykitten.pulchi.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uz.angrykitten.pulchi.domain.model.Wallet

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WalletDaoUpdateRateTest {

    @Test
    fun `updateRate touches only the rate column`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val dao = db.walletDao()
            val id = dao.insert(Wallet(name = "Card", icon = "", currency = "$", exchangeRateToBase = 1.0))
            // A concurrent edit (rename) lands between reading the wallets and syncing the rate.
            dao.update(dao.getById(id)!!.copy(name = "Visa"))
            dao.updateRate(id, 12_750.45)
            val w = dao.getById(id)!!
            assertEquals("Visa", w.name)
            assertEquals(12_750.45, w.exchangeRateToBase, 1e-9)
        } finally {
            db.close()
        }
    }
}
