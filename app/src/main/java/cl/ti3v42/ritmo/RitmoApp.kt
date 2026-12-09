package cl.ti3v42.ritmo

import android.app.Application
import cl.ti3v42.ritmo.bt.BtLink
import cl.ti3v42.ritmo.data.AppDatabase
import cl.ti3v42.ritmo.data.AuthRepository
import cl.ti3v42.ritmo.data.GameRepository

class RitmoApp : Application() {
    lateinit var db: AppDatabase
        private set
    lateinit var auth: AuthRepository
        private set
    lateinit var btA: BtLink
        private set
    lateinit var btB: BtLink
        private set
    lateinit var game: GameRepository
        private set

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.open(this)
        auth = AuthRepository(db.userDao())
        btA = BtLink(this)
        btB = BtLink(this)
        game = GameRepository(db.eventDao(), btA, btB, this)
    }
}
