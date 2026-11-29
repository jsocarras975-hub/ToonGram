package org.telegram.ui;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.TLRPC;
import org.telegram.messenger.ToonGramConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ListView.AdapterWithDiffUtils;
import org.telegram.ui.Components.RecyclerListView;

import java.util.ArrayList;
import java.util.Objects;

/**
 * ToonGram: settings screen for fork features. Reached from the chat-list
 * overflow menu ("ToonGram"). All values live in {@link ToonGramConfig}.
 */
public class ToonGramSettingsActivity extends BaseFragment {

    private RecyclerListView listView;
    private ListAdapter adapter;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);

        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle("ToonGram Settings");
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        fragmentView = new FrameLayout(context);
        FrameLayout frameLayout = (FrameLayout) fragmentView;

        listView = new RecyclerListView(context);
        listView.setSections();
        listView.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false) {
            @Override
            public boolean supportsPredictiveItemAnimations() {
                return false;
            }
        });
        listView.setVerticalScrollBarEnabled(false);
        listView.setSectionsDrawBackground(true);
        listView.setLayoutAnimation(null);
        listView.setAdapter(adapter = new ListAdapter());
        DefaultItemAnimator itemAnimator = new DefaultItemAnimator();
        itemAnimator.setDurations(350);
        itemAnimator.setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT);
        itemAnimator.setDelayAnimations(false);
        itemAnimator.setSupportsChangeAnimations(false);
        listView.setItemAnimator(itemAnimator);
        frameLayout.addView(listView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        listView.setOnItemClickListener((view, position) -> {
            if (position < 0 || position >= items.size()) {
                return;
            }
            ItemInner item = items.get(position);
            if (item.id == ID_GHOST) {
                boolean value = !ToonGramConfig.isGhostMode();
                ToonGramConfig.setGhostMode(value);
                ((TextCheckCell) view).setChecked(value);
            } else if (item.id == ID_ANTIDELETE) {
                boolean value = !ToonGramConfig.isAntiDelete();
                ToonGramConfig.setAntiDelete(value);
                ((TextCheckCell) view).setChecked(value);
            } else if (item.id == ID_FAKEPIN) {
                if (ToonGramConfig.hasFakePin()) {
                    AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
                    builder.setTitle("Fake PIN");
                    builder.setItems(new CharSequence[]{"Set new PIN", "Remove fake PIN"}, (dialog, which) -> {
                        if (which == 0) {
                            startFakePinSetup();
                        } else {
                            ToonGramConfig.clearFakePin();
                            updateItems(false);
                        }
                    });
                    builder.setNegativeButton("Cancel", null);
                    showDialog(builder.create());
                } else {
                    startFakePinSetup();
                }
            } else if (item.id == ID_STICKER_CONFIRM) {
                boolean value = !ToonGramConfig.isStickerConfirm();
                ToonGramConfig.setStickerConfirm(value);
                ((TextCheckCell) view).setChecked(value);
            } else if (item.id == ID_KEYWORDS) {
                AlertsCreator.createSimpleTextInputAlert(getParentActivity(), ToonGramSettingsActivity.this,
                        "Keyword filter",
                        "Incoming messages containing any of these words will not ring or show a notification. Separate words with commas.",
                        "word1, word2, ...",
                        ToonGramConfig.getKeywordsRaw(),
                        300,
                        "Save",
                        getResourceProvider(),
                        value -> {
                            ToonGramConfig.setKeywordsRaw(value);
                            updateItems(false);
                        });
            }
        });

        updateItems(false);

        return fragmentView;
    }

    private final ArrayList<ItemInner> oldItems = new ArrayList<>(), items = new ArrayList<>();

    private static final int ID_GHOST = 1;
    private static final int ID_STICKER_CONFIRM = 2;
    private static final int ID_KEYWORDS = 3;
    private static final int ID_ANTIDELETE = 4;
    private static final int ID_FAKEPIN = 5;

    // ToonGram fake PIN setup: enter PIN -> confirm PIN -> pick the account
    // the fake PIN should open.
    private void startFakePinSetup() {
        AlertsCreator.createSimpleTextInputAlert(getParentActivity(), ToonGramSettingsActivity.this,
                "Fake PIN",
                "Enter a code that is DIFFERENT from your real passcode. Typing it at the lock screen will open the account you pick next, instead of this one.",
                "PIN (4 or more characters)",
                "",
                32,
                "Next",
                getResourceProvider(),
                pin1 -> {
                    if (pin1 == null || pin1.trim().length() < 4) {
                        Toast.makeText(getParentActivity(), "Fake PIN must be at least 4 characters", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    AlertsCreator.createSimpleTextInputAlert(getParentActivity(), ToonGramSettingsActivity.this,
                            "Confirm fake PIN",
                            "Type the same code again.",
                            "PIN",
                            "",
                            32,
                            "Next",
                            getResourceProvider(),
                            pin2 -> {
                                if (!pin1.equals(pin2)) {
                                    Toast.makeText(getParentActivity(), "PINs do not match", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                showFakePinAccountPicker(pin1);
                            });
                });
    }

    private void showFakePinAccountPicker(String pin) {
        ArrayList<Integer> accounts = new ArrayList<>();
        ArrayList<String> labels = new ArrayList<>();
        for (int a = 0; a < UserConfig.MAX_ACCOUNT_COUNT; a++) {
            if (a == UserConfig.selectedAccount) {
                continue;
            }
            UserConfig config = UserConfig.getInstance(a);
            if (config != null && config.isClientActivated()) {
                accounts.add(a);
                TLRPC.User user = config.getCurrentUser();
                labels.add("Account " + (a + 1) + (user != null ? " - " + UserObject.getUserName(user) : ""));
            }
        }
        if (accounts.isEmpty()) {
            Toast.makeText(getParentActivity(), "Add a second account first (menu - Add Account), then set the fake PIN", Toast.LENGTH_LONG).show();
            return;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
        builder.setTitle("Fake PIN opens");
        builder.setItems(labels.toArray(new CharSequence[0]), (dialog, which) -> {
            ToonGramConfig.setFakePin(pin, accounts.get(which));
            updateItems(false);
            Toast.makeText(getParentActivity(), "Fake PIN set", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Cancel", null);
        showDialog(builder.create());
    }

    private void updateItems(boolean animated) {
        oldItems.clear();
        oldItems.addAll(items);
        items.clear();

        items.add(new ItemInner(VIEW_TYPE_HEADER, 0, "Privacy"));
        items.add(new ItemInner(VIEW_TYPE_CHECK, ID_GHOST, "Ghost mode"));
        items.add(new ItemInner(VIEW_TYPE_SHADOW, 0, "When on, ToonGram does not send read receipts or typing indicators. Chats still appear read on this device, and other people simply never see the blue ticks or \"typing...\"."));
        items.add(new ItemInner(VIEW_TYPE_CHECK, ID_ANTIDELETE, "Anti-delete"));
        items.add(new ItemInner(VIEW_TYPE_SHADOW, 0, "When on, messages other people delete \"for everyone\" stay visible on this device. Auto-delete (disappearing) messages may also stay until the app fully resyncs. Secret chats are not covered."));

        items.add(new ItemInner(VIEW_TYPE_HEADER, 0, "Messages"));
        items.add(new ItemInner(VIEW_TYPE_CHECK, ID_STICKER_CONFIRM, "Confirm sticker & GIF sends"));
        items.add(new ItemInner(VIEW_TYPE_SHADOW, 0, "Ask for confirmation before a sticker or GIF is sent when you tap it in the picker."));

        items.add(new ItemInner(VIEW_TYPE_HEADER, 0, "Keyword filter"));
        String keywords = ToonGramConfig.getKeywordsRaw();
        items.add(new ItemInner(VIEW_TYPE_TEXT_SETTINGS, ID_KEYWORDS, "Filtered words", TextUtils.isEmpty(keywords) ? "Off" : keywords));
        items.add(new ItemInner(VIEW_TYPE_SHADOW, 0, "Filtered messages still arrive and sync normally - only their notifications are silenced."));

        items.add(new ItemInner(VIEW_TYPE_HEADER, 0, "Fake PIN"));
        String fakePinStatus = ToonGramConfig.hasFakePin() ? "On - opens Account " + (ToonGramConfig.getFakePinAccount() + 1) : "Off";
        items.add(new ItemInner(VIEW_TYPE_TEXT_SETTINGS, ID_FAKEPIN, "Fake PIN", fakePinStatus));
        items.add(new ItemInner(VIEW_TYPE_SHADOW, 0, "Requires the Telegram passcode lock to be turned on, and a second account added to the app. Entering this code at the lock screen opens the chosen account instead of your main one."));

        items.add(new ItemInner(VIEW_TYPE_SHADOW, 0, "Translator: the message Translate option and whole-chat translation are enabled without Premium. ToonGram settings are stored only on this device."));

        if (adapter == null) {
            return;
        }
        if (animated) {
            adapter.setItems(oldItems, items);
        } else {
            adapter.notifyDataSetChanged();
        }
    }

    private final static int VIEW_TYPE_HEADER = 0;
    private final static int VIEW_TYPE_CHECK = 1;
    private final static int VIEW_TYPE_SHADOW = 2;
    private final static int VIEW_TYPE_TEXT_SETTINGS = 3;

    private static class ItemInner extends AdapterWithDiffUtils.Item {
        public CharSequence text;
        public CharSequence value;
        public int id;

        public ItemInner(int viewType, int id, CharSequence text) {
            this(viewType, id, text, null);
        }

        public ItemInner(int viewType, int id, CharSequence text, CharSequence value) {
            super(viewType, false);
            this.id = id;
            this.text = text;
            this.value = value;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ItemInner item = (ItemInner) o;
            return id == item.id && Objects.equals(text, item.text) && Objects.equals(value, item.value);
        }
    }

    private class ListAdapter extends AdapterWithDiffUtils {
        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view;
            if (viewType == VIEW_TYPE_HEADER) {
                view = new HeaderCell(getContext());
            } else if (viewType == VIEW_TYPE_CHECK) {
                view = new TextCheckCell(getContext());
            } else if (viewType == VIEW_TYPE_TEXT_SETTINGS) {
                view = new TextSettingsCell(getContext());
            } else {
                view = new TextInfoPrivacyCell(getContext());
            }
            return new RecyclerListView.Holder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (position < 0 || position >= items.size()) {
                return;
            }
            ItemInner item = items.get(position);
            final boolean divider = position + 1 < items.size() && items.get(position + 1).viewType == item.viewType;
            if (holder.getItemViewType() == VIEW_TYPE_HEADER) {
                ((HeaderCell) holder.itemView).setText(item.text);
            } else if (holder.getItemViewType() == VIEW_TYPE_SHADOW) {
                TextInfoPrivacyCell cell = (TextInfoPrivacyCell) holder.itemView;
                if (TextUtils.isEmpty(item.text)) {
                    cell.setFixedSize(12);
                    cell.setText(null);
                } else {
                    cell.setFixedSize(0);
                    cell.setText(item.text);
                }
            } else if (holder.getItemViewType() == VIEW_TYPE_CHECK) {
                TextCheckCell cell = (TextCheckCell) holder.itemView;
                boolean checked;
                if (item.id == ID_GHOST) {
                    checked = ToonGramConfig.isGhostMode();
                } else if (item.id == ID_ANTIDELETE) {
                    checked = ToonGramConfig.isAntiDelete();
                } else if (item.id == ID_STICKER_CONFIRM) {
                    checked = ToonGramConfig.isStickerConfirm();
                } else {
                    return;
                }
                cell.setTextAndCheck(item.text, checked, divider);
            } else if (holder.getItemViewType() == VIEW_TYPE_TEXT_SETTINGS) {
                TextSettingsCell cell = (TextSettingsCell) holder.itemView;
                cell.setTextAndValue(item.text, item.value, divider);
            }
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        @Override
        public boolean isEnabled(RecyclerView.ViewHolder holder) {
            return holder.getItemViewType() != VIEW_TYPE_SHADOW && holder.getItemViewType() != VIEW_TYPE_HEADER;
        }

        @Override
        public int getItemViewType(int position) {
            if (position < 0 || position >= items.size()) {
                return 0;
            }
            return items.get(position).viewType;
        }
    }
}
