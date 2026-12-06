package osm.mapnotes.preferences;

import android.content.Context;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class PreferenceRecyclerView extends RecyclerView
{
  public PreferenceRecyclerView(@NonNull Context context)
  {
    super(context);
  }

  public PreferenceRecyclerView(@NonNull Context context, @Nullable AttributeSet attrs)
  {
    super(context, attrs);
  }

  public PreferenceRecyclerView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr)
  {
    super(context, attrs, defStyleAttr);
  }

  public void init(@NonNull Context context, List<PreferenceItem> itemList,
                   PreferenceItemClickedListener listener)
  {
    // Set LayoutManager.
    setLayoutManager(new LinearLayoutManager(context));

    // Set Adapter.
    setAdapter(new PreferenceAdapter(itemList, listener));
  }
}
