package cn.edu.sicnu.cs.stu.baixinyuan.cet4.feature;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 两行列表的通用适配器，题干列表 / 错题列表都用它。 */
public final class RowAdapter<T> extends BaseAdapter {

    public interface Binder<T> {
        String title(T item);

        String subtitle(T item);
    }

    private final LayoutInflater inflater;
    private final Binder<T> binder;
    private final List<T> items = new ArrayList<>();

    public RowAdapter(android.content.Context ctx, Binder<T> binder) {
        this.inflater = LayoutInflater.from(ctx);
        this.binder = binder;
    }

    public void submit(List<T> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    public T itemAt(int position) {
        return position >= 0 && position < items.size() ? items.get(position) : null;
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = inflater.inflate(R.layout.f_item_group, parent, false);
        }
        T item = items.get(position);
        TextView title = view.findViewById(R.id.tv_row_title);
        TextView sub = view.findViewById(R.id.tv_row_sub);
        title.setText(binder.title(item));
        String s = binder.subtitle(item);
        sub.setText(s);
        sub.setVisibility(s == null || s.isEmpty() ? View.GONE : View.VISIBLE);
        return view;
    }
}
