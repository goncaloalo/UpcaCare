package pt.upcacare.app;

import androidx.room.Dao;
import androidx.room.Database;
import androidx.room.Entity;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.PrimaryKey;
import androidx.room.Query;
import androidx.room.RoomDatabase;

@Database(entities = DemoDatabase.DemoDose.class, version = 1, exportSchema = false)
public abstract class DemoDatabase extends RoomDatabase {
    public abstract DoseDao doses();

    @Entity(tableName = "demo_doses")
    public static class DemoDose {
        @PrimaryKey public int id = 1;
    }

    @Dao
    public interface DoseDao {
        @Query("SELECT EXISTS(SELECT 1 FROM demo_doses WHERE id = 1)")
        boolean isConfirmed();

        @Insert(onConflict = OnConflictStrategy.IGNORE)
        void confirm(DemoDose dose);

        @Query("DELETE FROM demo_doses WHERE id = 1")
        void reset();
    }
}
