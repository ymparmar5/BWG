package com.example.focus.ui;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.ChatPermissionEngine;
import com.example.focus.engine.SubscriptionEngine;
import com.example.focus.model.ChatConversation;
import com.example.focus.model.ChatConversation.ChatMessage;
import com.example.focus.util.ThemeHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Permission-gated, text-only messaging screen mirroring Focus backend rules:
 * - Opt-in switch ("Allow chat requests") defaults to OFF
 * - New conversations begin as PENDING requests; ZERO messages allowed until accepted
 * - Recipient explicitly accepts, declines, or blocks; either member can revoke permission anytime
 * - Built-in safety filter blocks links and unsafe text.
 */
public class ChatActivity extends AppCompatActivity {

    private static final int TAB_CHATS = 0;
    private static final int TAB_REQUESTS = 1;
    private static final int TAB_NEW = 2;

    private FocusPreferences prefs;
    private int activeTab = TAB_CHATS;
    private String openConversationId = null;

    private int colorBg;
    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;
    private int colorSurface;

    private View layoutList;
    private View layoutThread;
    private LinearLayout containerBody;
    private LinearLayout containerMessages;
    private ScrollView scrollMessages;
    private TextView tvThreadPeer;
    private EditText editThreadInput;
    private TextView tabRequests;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);

        PageLayoutHelper page = PageLayoutHelper.bind(this, R.layout.activity_chat, "Messages", null, null);
        page.backButton.setOnClickListener(v -> {
            if (openConversationId != null) {
                closeThread();
            } else {
                finish();
            }
        });

        colorBg = resolveColor(android.R.attr.colorBackground, R.color.theme_bg_dark);
        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);
        colorSurface = resolveColor(R.attr.focusSurfaceColor, R.color.theme_surface_dark);

        layoutList = findViewById(R.id.layout_chat_list);
        layoutThread = findViewById(R.id.layout_chat_thread);
        containerBody = findViewById(R.id.container_chat_body);
        containerMessages = findViewById(R.id.container_thread_messages);
        scrollMessages = findViewById(R.id.scroll_thread_messages);
        tvThreadPeer = findViewById(R.id.tv_thread_peer);
        editThreadInput = findViewById(R.id.edit_thread_input);
        tabRequests = findViewById(R.id.tab_chat_requests);

        SwitchCompat swAllow = findViewById(R.id.sw_chat_allow_requests);
        swAllow.setChecked(prefs.isAllowChatRequests());
        swAllow.setOnCheckedChangeListener((b, checked) -> {
            prefs.setAllowChatRequests(checked);
            Toast.makeText(this,
                    checked ? "Others can now send chat requests" : "Chat requests disabled",
                    Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.tab_chat_active).setOnClickListener(v -> {
            activeTab = TAB_CHATS;
            renderList();
        });
        tabRequests.setOnClickListener(v -> {
            activeTab = TAB_REQUESTS;
            renderList();
        });
        findViewById(R.id.tab_chat_new).setOnClickListener(v -> {
            activeTab = TAB_NEW;
            renderList();
        });

        findViewById(R.id.btn_thread_send).setOnClickListener(v -> sendMessageInOpenThread());
        findViewById(R.id.btn_thread_revoke).setOnClickListener(v -> revokeOpenThread());
        findViewById(R.id.btn_thread_block).setOnClickListener(v -> blockOpenThreadPeer());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (openConversationId != null) {
                    closeThread();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (openConversationId != null) {
            renderThread();
        } else {
            renderList();
        }
    }

    private void renderList() {
        layoutThread.setVisibility(View.GONE);
        layoutList.setVisibility(View.VISIBLE);

        Set<String> blocked = prefs.getBlockedChatUsers();
        List<ChatConversation> all = prefs.getChatConversations();
        List<ChatConversation> accepted = new ArrayList<>();
        List<ChatConversation> incoming = new ArrayList<>();
        List<ChatConversation> outgoing = new ArrayList<>();

        for (ChatConversation c : all) {
            if (ChatPermissionEngine.isUserBlocked(blocked, c.peerUsername)) continue;
            if (c.isAccepted()) accepted.add(c);
            else if (c.isIncomingPending()) incoming.add(c);
            else if (c.isOutgoingPending()) outgoing.add(c);
        }

        tabRequests.setText(incoming.isEmpty() ? "Requests" : "Requests (" + incoming.size() + ")");
        findViewById(R.id.tab_chat_active).setSelected(activeTab == TAB_CHATS);
        tabRequests.setSelected(activeTab == TAB_REQUESTS);
        findViewById(R.id.tab_chat_new).setSelected(activeTab == TAB_NEW);

        containerBody.removeAllViews();

        if (activeTab == TAB_CHATS) {
            if (accepted.isEmpty()) {
                addEmptyText("No approved chats yet.\nAccept a request in Requests or send one in New.");
                return;
            }
            for (int i = 0; i < accepted.size(); i++) {
                addAcceptedRow(accepted.get(i));
                if (i < accepted.size() - 1) addDivider();
            }
        } else if (activeTab == TAB_REQUESTS) {
            addSectionLabel("INCOMING REQUESTS");
            if (incoming.isEmpty()) {
                addEmptyText("No incoming requests.");
            } else {
                for (int i = 0; i < incoming.size(); i++) {
                    addIncomingRequestRow(incoming.get(i));
                    if (i < incoming.size() - 1) addDivider();
                }
            }

            addSectionLabel("SENT (WAITING FOR PERMISSION)");
            if (outgoing.isEmpty()) {
                addEmptyText("No outgoing requests.");
            } else {
                for (int i = 0; i < outgoing.size(); i++) {
                    addOutgoingRequestRow(outgoing.get(i));
                    if (i < outgoing.size() - 1) addDivider();
                }
            }

            if (!blocked.isEmpty()) {
                addSectionLabel("BLOCKED USERS");
                for (String handle : blocked) {
                    addBlockedRow(handle);
                }
            }
        } else {
            renderNewRequestForm(blocked);
        }
    }

    private void addAcceptedRow(ChatConversation c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackgroundResource(R.drawable.bg_flat_row_press);
        int padV = dimenPx(R.dimen.space_md);
        row.setPadding(0, padV, 0, padV);
        row.setOnClickListener(v -> openThread(c.id));

        TextView title = new TextView(this);
        title.setText(c.peerUsername);
        title.setTextColor(colorPrimary);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        row.addView(title);

        String last = c.messages.isEmpty()
                ? "Permission granted · Tap to start chatting"
                : c.messages.get(c.messages.size() - 1).text;
        TextView sub = new TextView(this);
        sub.setText(last);
        sub.setTextColor(colorSecondary);
        sub.setMaxLines(1);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(2);
        sub.setLayoutParams(sLp);
        row.addView(sub);

        containerBody.addView(row);
    }

    private void addIncomingRequestRow(ChatConversation c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        int padV = dimenPx(R.dimen.space_md);
        row.setPadding(0, padV, 0, padV);

        TextView title = new TextView(this);
        title.setText(c.peerUsername + " wants to chat");
        title.setTextColor(colorPrimary);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        row.addView(title);

        if (!c.introNote.isEmpty()) {
            TextView intro = new TextView(this);
            intro.setText("\"" + c.introNote + "\"");
            intro.setTextColor(colorSecondary);
            intro.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            iLp.topMargin = dp(4);
            intro.setLayoutParams(iLp);
            row.addView(intro);
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        aLp.topMargin = dp(10);
        actions.setLayoutParams(aLp);

        actions.addView(makeChip("Accept", () -> {
            if (!ChatPermissionEngine.canAcceptOrDecline(c)) return;
            c.status = ChatConversation.STATUS_ACCEPTED;
            c.updatedAtMs = System.currentTimeMillis();
            prefs.upsertChatConversation(c);
            activeTab = TAB_CHATS;
            Toast.makeText(this, "Chat allowed with " + c.peerUsername, Toast.LENGTH_SHORT).show();
            renderList();
        }));
        actions.addView(makeChip("Decline", () -> {
            c.status = ChatConversation.STATUS_DECLINED;
            c.updatedAtMs = System.currentTimeMillis();
            prefs.upsertChatConversation(c);
            renderList();
        }));
        actions.addView(makeChip("Block", () -> {
            prefs.blockChatUser(c.peerUsername);
            c.status = ChatConversation.STATUS_DECLINED;
            prefs.upsertChatConversation(c);
            renderList();
        }));

        row.addView(actions);
        containerBody.addView(row);
    }

    private void addOutgoingRequestRow(ChatConversation c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int padV = dimenPx(R.dimen.space_md);
        row.setPadding(0, padV, 0, padV);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText(c.peerUsername);
        title.setTextColor(colorPrimary);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Pending permission · Cannot message until accepted");
        sub.setTextColor(colorSecondary);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
        col.addView(sub);
        row.addView(col);

        row.addView(makeChip("Cancel", () -> {
            prefs.deleteChatConversation(c.id);
            renderList();
        }));

        containerBody.addView(row);
    }

    private void addBlockedRow(String handle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int padV = dimenPx(R.dimen.space_sm);
        row.setPadding(0, padV, 0, padV);

        TextView tv = new TextView(this);
        tv.setText(handle);
        tv.setTextColor(colorSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tv);

        row.addView(makeChip("Unblock", () -> {
            prefs.unblockChatUser(handle);
            renderList();
        }));
        containerBody.addView(row);
    }

    private void renderNewRequestForm(Set<String> blocked) {
        addSectionLabel("REQUEST PERMISSION TO CHAT");

        EditText handleInput = new EditText(this);
        handleInput.setHint("@username (e.g. calm_falcon_4821)");
        handleInput.setSingleLine(true);
        containerBody.addView(handleInput);

        EditText introInput = new EditText(this);
        introInput.setHint("Short intro note (optional, no links)");
        introInput.setMinLines(2);
        introInput.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        iLp.topMargin = dp(10);
        introInput.setLayoutParams(iLp);
        containerBody.addView(introInput);

        Button btnSendReq = new Button(this, null, 0, R.style.Widget_Focus_Button_Primary);
        btnSendReq.setText("Send Chat Request");
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = dp(14);
        btnSendReq.setLayoutParams(bLp);
        btnSendReq.setOnClickListener(v -> {
            String rawHandle = handleInput.getText() != null ? handleInput.getText().toString().trim() : "";
            String intro = introInput.getText() != null ? introInput.getText().toString().trim() : "";
            String err = ChatPermissionEngine.checkRequestError(rawHandle, intro, blocked);
            if (err != null) {
                Toast.makeText(this, err, Toast.LENGTH_LONG).show();
                return;
            }
            String norm = ChatConversation.normalizeHandle(rawHandle);
            for (ChatConversation existing : prefs.getChatConversations()) {
                if (norm.equalsIgnoreCase(existing.peerUsername)) {
                    if (existing.isAccepted()) {
                        openThread(existing.id);
                        return;
                    }
                    Toast.makeText(this, "A request with " + norm + " already exists (" + existing.status + ").",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            ChatConversation req = new ChatConversation(
                    UUID.randomUUID().toString(),
                    norm,
                    ChatConversation.STATUS_PENDING,
                    true,
                    intro,
                    System.currentTimeMillis()
            );
            prefs.upsertChatConversation(req);
            activeTab = TAB_REQUESTS;
            Toast.makeText(this, "Request saved. Messaging unlocks only after approval.", Toast.LENGTH_LONG).show();
            renderList();
        });
        containerBody.addView(btnSendReq);
    }

    private void openThread(String conversationId) {
        openConversationId = conversationId;
        renderThread();
    }

    private void closeThread() {
        openConversationId = null;
        renderList();
    }

    private void renderThread() {
        ChatConversation conv = prefs.findChatConversation(openConversationId);
        if (conv == null || !conv.isAccepted()
                || ChatPermissionEngine.isUserBlocked(prefs.getBlockedChatUsers(), conv.peerUsername)) {
            closeThread();
            return;
        }
        layoutList.setVisibility(View.GONE);
        layoutThread.setVisibility(View.VISIBLE);
        tvThreadPeer.setText(conv.peerUsername);

        containerMessages.removeAllViews();
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        if (conv.messages.isEmpty()) {
            addEmptyTextIn(containerMessages, "Permission approved. Start a respectful, text-only conversation.");
            return;
        }
        for (ChatMessage m : conv.messages) {
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setGravity(m.fromMe ? Gravity.END : Gravity.START);
            LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            wLp.bottomMargin = dp(8);
            wrap.setLayoutParams(wLp);

            TextView bubble = new TextView(this);
            bubble.setText(m.text);
            bubble.setTextColor(m.fromMe ? colorBg : colorPrimary);
            bubble.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            bubble.setPadding(dp(12), dp(8), dp(12), dp(8));
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(14));
            gd.setColor(m.fromMe ? colorPrimary : colorSurface);
            bubble.setBackground(gd);
            wrap.addView(bubble);

            TextView meta = new TextView(this);
            meta.setText(fmt.format(new Date(m.createdAtMs)));
            meta.setTextColor(colorSecondary);
            meta.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_label_sm));
            wrap.addView(meta);

            containerMessages.addView(wrap);
        }
        scrollMessages.post(() -> scrollMessages.fullScroll(View.FOCUS_DOWN));
    }

    private void sendMessageInOpenThread() {
        ChatConversation conv = prefs.findChatConversation(openConversationId);
        if (conv == null) return;
        String text = editThreadInput.getText() != null ? editThreadInput.getText().toString().trim() : "";
        boolean blocked = ChatPermissionEngine.isUserBlocked(prefs.getBlockedChatUsers(), conv.peerUsername);
        if (!conv.isAccepted() || blocked) {
            Toast.makeText(this, "Chat permission is not active", Toast.LENGTH_SHORT).show();
            closeThread();
            return;
        }
        if (!ChatPermissionEngine.isSafeText(text)) {
            Toast.makeText(this, "Remove links or unsafe words before sending", Toast.LENGTH_LONG).show();
            return;
        }
        SubscriptionEngine.SubscriptionState sub = prefs.getSubscriptionState();
        String myHandle = !sub.username.isEmpty() ? sub.getDisplayHandle() : "You";
        long now = System.currentTimeMillis();
        conv.messages.add(new ChatMessage(UUID.randomUUID().toString(), myHandle, text, true, now));
        conv.updatedAtMs = now;
        prefs.upsertChatConversation(conv);
        editThreadInput.setText("");
        renderThread();
    }

    private void revokeOpenThread() {
        ChatConversation conv = prefs.findChatConversation(openConversationId);
        if (conv == null) return;
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Revoke Chat Permission")
                .setMessage("Stop messaging with " + conv.peerUsername + "?")
                .setPositiveButton("Revoke", (d, w) -> {
                    conv.status = ChatConversation.STATUS_DECLINED;
                    conv.updatedAtMs = System.currentTimeMillis();
                    prefs.upsertChatConversation(conv);
                    closeThread();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void blockOpenThreadPeer() {
        ChatConversation conv = prefs.findChatConversation(openConversationId);
        if (conv == null) return;
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Block " + conv.peerUsername)
                .setMessage("They will be blocked from requesting or messaging you.")
                .setPositiveButton("Block", (d, w) -> {
                    prefs.blockChatUser(conv.peerUsername);
                    conv.status = ChatConversation.STATUS_DECLINED;
                    prefs.upsertChatConversation(conv);
                    closeThread();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private TextView makeChip(String text, Runnable onClick) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setBackgroundResource(R.drawable.bg_chip_glass);
        chip.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
        chip.setPadding(dp(12), dp(6), dp(12), dp(6));
        chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp(8));
        chip.setLayoutParams(lp);
        chip.setOnClickListener(v -> onClick.run());
        return chip;
    }

    private void addSectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dimenPx(R.dimen.section_gap_top);
        lp.bottomMargin = dimenPx(R.dimen.section_gap_bottom);
        tv.setLayoutParams(lp);
        containerBody.addView(tv);
    }

    private void addEmptyText(String text) {
        addEmptyTextIn(containerBody, text);
    }

    private void addEmptyTextIn(LinearLayout target, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(colorSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        tv.setPadding(0, dp(8), 0, dp(8));
        target.addView(tv);
    }

    private void addDivider() {
        View div = new View(this);
        div.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
        div.setBackgroundColor(colorDivider);
        containerBody.addView(div);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int dimenPx(int dimenRes) {
        return getResources().getDimensionPixelSize(dimenRes);
    }

    private int resolveColor(int attrRes, int fallbackRes) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attrRes, tv, true)) {
            return tv.resourceId != 0 ? ContextCompat.getColor(this, tv.resourceId) : tv.data;
        }
        return ContextCompat.getColor(this, fallbackRes);
    }
}
