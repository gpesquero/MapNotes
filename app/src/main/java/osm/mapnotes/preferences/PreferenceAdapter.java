package osm.mapnotes.preferences;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import osm.mapnotes.R;

import java.util.List;

public class PreferenceAdapter extends RecyclerView.Adapter<PreferenceAdapter.PreferenceViewHolder>
{
  private final List<PreferenceItem> mPreferenceItemList;
  PreferenceItemClickedListener mListener;

  // Constructor.
  public PreferenceAdapter(List<PreferenceItem> list, PreferenceItemClickedListener listener)
  {
    mPreferenceItemList = list;
    mListener = listener;
  }

  @NonNull
  @Override
  public PreferenceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType)
  {
    View view = LayoutInflater.from(parent.getContext())
                              .inflate(R.layout.preference_list_item, parent, false);
    return new PreferenceViewHolder(view, mListener);
  }

  @Override
  public void onBindViewHolder(@NonNull PreferenceViewHolder holder, int position)
  {
    PreferenceItem item = mPreferenceItemList.get(position);

    holder.mTitle.setText(item.mTitle);

    if (item.mSubTitle == null)
      holder.mSubTitle.setVisibility(View.GONE);
    else
    {
      holder.mSubTitle.setVisibility(View.VISIBLE);
      holder.mSubTitle.setText(item.mSubTitle);
    }

    holder.mIcon.setImageResource(item.mIconId);

    holder.mItemId = item.mItemId;
  }

  @Override
  public int getItemCount()
  {
    return mPreferenceItemList.size();
  }

  // ViewHolder class.
  static public class PreferenceViewHolder extends RecyclerView.ViewHolder
    implements View.OnClickListener
  {
    PreferenceItemClickedListener mListener;
    TextView mTitle;
    TextView mSubTitle;
    ImageView mIcon;
    int mItemId;

    public PreferenceViewHolder(@NonNull View itemView, PreferenceItemClickedListener listener)
    {
      super(itemView);

      mListener = listener;

      mTitle = itemView.findViewById(R.id.title);
      mSubTitle = itemView.findViewById(R.id.subtitle);
      mIcon = itemView.findViewById(R.id.icon);

      itemView.setOnClickListener(this);
    }

    @Override
    public void onClick(View view)
    {
      if (mListener != null)
        mListener.onPreferenceItemClicked(mItemId);
    }
  }
}
