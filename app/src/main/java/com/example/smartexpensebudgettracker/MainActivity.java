package com.example.smartexpensebudgettracker;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Locale;
import java.util.Map;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private static final int GREEN=Color.rgb(8,127,115), DARK=Color.rgb(23,49,46), RED=Color.rgb(174,45,45), MUTED=Color.rgb(85,106,103);
    private static final long MAX_CENTS=100000000000L;
    private CloudStore db;
    private com.google.firebase.auth.FirebaseAuth firebaseAuth;
    private LinearLayout content;
    private ScrollView scroll;
    private String user=null;
    private String screen="login";
    private boolean authBusy=false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        content = findViewById(R.id.content);
        scroll = findViewById(R.id.scroll);

        // Keep content clear of system bars, display cutouts and keyboard.
        WindowCompat.getInsetsController(getWindow(), scroll)
                .setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), scroll)
                .setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(scroll, (v, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(scroll);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (authBusy) return;
                if (user != null && !screen.equals("dashboard") && !screen.equals("loading")) {
                    dashboard();
                } else if (screen.equals("register")) {
                    auth(false);
                } else {
                    setEnabled(false);
                    try {
                        getOnBackPressedDispatcher().onBackPressed();
                    } finally {
                        setEnabled(true);
                    }
                }
            }
        });
        firebaseAuth=com.google.firebase.auth.FirebaseAuth.getInstance();
        db=new CloudStore();
        if(firebaseAuth.getCurrentUser()==null) auth(false);
        else {user=firebaseAuth.getCurrentUser().getUid(); loadDashboard();}
    }
    private void loadDashboard() {
        reset("loading"); heading("Smart Budget","Loading your cloud data...");
        cloud(()->db.load(user),this::dashboard,()->{
            reset("loading"); heading("Connection problem","Check internet and Firestore rules, then retry.");
            button(content,"Retry",true,this::loadDashboard);
            button(content,"Log out",false,this::logout);
        });
    }
    private void logout() {firebaseAuth.signOut(); user=null; db.clear(); auth(false);}
    private interface CloudWork {void run() throws Exception;}
    private void cloud(CloudWork work,Runnable success,Runnable failure) {
        if(authBusy) return;
        authBusy=true;
        LinearLayout loading = new LinearLayout(this);
        loading.setOrientation(LinearLayout.HORIZONTAL);
        loading.setGravity(android.view.Gravity.CENTER_VERTICAL);
        loading.setPadding(dp(24), dp(20), dp(24), dp(20));
        ProgressBar indicator = new ProgressBar(this);
        loading.addView(indicator, new LinearLayout.LayoutParams(dp(36), dp(36)));
        TextView message = new TextView(this);
        message.setText("Connecting to Firebase...");
        message.setTextColor(DARK);
        message.setPadding(dp(16), 0, 0, 0);
        loading.addView(message, new LinearLayout.LayoutParams(-2, -2));
        AlertDialog progress = new AlertDialog.Builder(this)
                .setView(loading).setCancelable(false).create();
        progress.show();
        new Thread(()->{
            Exception error=null;
            try {work.run();}catch(Exception ex){error=ex;}
            final Exception result=error;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                progress.dismiss(); authBusy=false;
                if(result==null) success.run();
                else {msg("Cloud operation not confirmed. Check connection and refresh before retrying."); if(failure!=null)failure.run();}
            });
        }).start();
    }
    private int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable background(int color,int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private void reset(String name) { screen=name; content.removeAllViews(); scroll.scrollTo(0,0); }
    private void text(LinearLayout parent,String value,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if(bold) t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        t.setPadding(0,dp(5),0,dp(5)); parent.addView(t);
    }
    private void heading(String name,String subtitle) {
        text(content,name,28,DARK,true); text(content,subtitle,14,MUTED,false);
    }
    private LinearLayout card() {
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(background(Color.WHITE,14)); box.setPadding(dp(16),dp(12),dp(16),dp(12));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.setMargins(0,dp(10),0,dp(4));
        content.addView(box,p); return box;
    }
    private EditText input(LinearLayout parent,String label,int type) {
        text(parent,label,14,DARK,true); EditText e=new EditText(this); e.setTextColor(DARK);
        e.setTextSize(16); e.setSingleLine(true); e.setInputType(type); e.setHint(label);
        parent.addView(e,new LinearLayout.LayoutParams(-1,-2)); return e;
    }
    private Button button(LinearLayout parent,String label,boolean primary,Runnable action) {
        Button b=new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(15);
        b.setTextColor(primary?Color.WHITE:GREEN);
        b.setBackgroundTintList(ColorStateList.valueOf(primary?GREEN:Color.rgb(224,240,237)));
        b.setOnClickListener(v->action.run()); parent.addView(b,new LinearLayout.LayoutParams(-1,dp(52))); return b;
    }
    private Spinner spinner(LinearLayout parent,String label,List<String> values) {
        text(parent,label,14,DARK,true); Spinner s=new Spinner(this);
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,values);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); s.setAdapter(a);
        parent.addView(s,new LinearLayout.LayoutParams(-1,dp(48))); return s;
    }
    private void msg(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }
    private String value(EditText e) { return e.getText().toString().trim(); }
    private long amount(EditText e) {
        try {
            String raw=value(e);
            if(!raw.matches("[0-9]+(\\.[0-9]{1,2})?")) throw new NumberFormatException();
            long cents=new BigDecimal(raw).movePointRight(2).longValueExact();
            if(cents<=0 || cents>MAX_CENTS) throw new NumberFormatException();
            return cents;
        } catch(ArithmeticException | NumberFormatException ex) { e.setError("Enter a positive amount (up to 2 decimal places)"); return -1; }
    }
    private String money(long cents) { return "Rs. "+String.format(Locale.US,"%,.2f",BigDecimal.valueOf(cents,2)); }
    private String month() { return YearMonth.now().toString(); }
    private String today() { return LocalDate.now().toString(); }
    private void auth(boolean register) {
        reset(register?"register":"login"); heading("Smart Budget",register?"Create a Firebase account":"Track your money, one day at a time");
        LinearLayout box=card(); text(box,register?"Register":"Welcome back",22,DARK,true);
        EditText email=input(box,"Email",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText pass=input(box,"Password",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Button submit=button(box,register?"Create account":"Log in",true,()->{});
        Button switchMode=button(box,register?"Already registered? Log in":"New user? Register",false,()->{if(!authBusy) auth(!register);});
        submit.setOnClickListener(v->{
            if(authBusy) return;
            String address=value(email).toLowerCase(Locale.ROOT), password=pass.getText().toString();
            if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {email.setError("Enter a valid email");return;}
            if(password.length()<8 || password.length()>128) {pass.setError("Use 8–128 characters");return;}
            authBusy=true; submit.setEnabled(false); switchMode.setEnabled(false);
            com.google.android.gms.tasks.Task<com.google.firebase.auth.AuthResult> task=register?
                    firebaseAuth.createUserWithEmailAndPassword(address,password):firebaseAuth.signInWithEmailAndPassword(address,password);
            task.addOnCompleteListener(this,result->{
                authBusy=false; submit.setEnabled(true); switchMode.setEnabled(true);
                if(result.isSuccessful() && firebaseAuth.getCurrentUser()!=null){
                    user=firebaseAuth.getCurrentUser().getUid(); pass.setText(""); loadDashboard();
                } else msg("Authentication failed. Check email, password and connection.");
            });
        });
        text(content,"Firebase account • Internet required",13,MUTED,false);
    }
    private void dashboard() {
        reset("dashboard"); heading("Dashboard","Your personal finance overview");
        long income=db.total(user,"Income",""), expense=db.total(user,"Expense","");
        LinearLayout summary=card(); text(summary,"Total balance",15,MUTED,true);
        text(summary,money(income-expense),32,income>=expense?GREEN:RED,true);
        text(summary,"Total income: "+money(income),16,GREEN,false);
        text(summary,"Total expenses: "+money(expense),16,RED,false);
        LinearLayout day=card(); text(day,"Today · "+today(),18,DARK,true);
        text(day,"Income: "+money(db.total(user,"Income",today())),15,DARK,false);
        text(day,"Expenses: "+money(db.total(user,"Expense",today())),15,DARK,false);
        LinearLayout budget=card(); text(budget,"Monthly budget · "+month(),18,DARK,true);
        long spent=db.total(user,"Expense",month()), limit=db.budget(user,month());
        text(budget,"Spent: "+money(spent),16,DARK,false);
        if(limit>0) {
            text(budget,"Limit: "+money(limit),15,DARK,false);
            ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            p.setMax(100); p.setProgress((int)Math.min(100,100.0*spent/limit));
            p.setProgressTintList(ColorStateList.valueOf(spent>=limit?RED:GREEN)); budget.addView(p,new LinearLayout.LayoutParams(-1,dp(12)));
            text(budget,spent>limit?"Warning: monthly budget exceeded by "+money(spent-limit):spent==limit?"Monthly budget reached":"Remaining: "+money(limit-spent),15,spent>=limit?RED:GREEN,true);
        } else text(budget,"No budget set for this month",15,MUTED,false);
        button(budget,"Set monthly budget",false,this::budgetScreen);
        button(content,"+ Add income / expense",true,this::entryScreen);
        button(content,"Categories & reports",false,this::reportScreen);
        spendingChart();
        button(content,"Transaction history",false,this::history);
        button(content,"Refresh cloud data",false,this::loadDashboard);
        button(content,"Log out",false,this::logout);
    }
    private void entryScreen() {
        reset("entry"); heading("Add transaction","Record income or daily spending");
        LinearLayout box=card(); Spinner type=spinner(box,"Transaction type",java.util.Arrays.asList("Expense","Income"));
        EditText amt=input(box,"Amount (LKR)",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner category=spinner(box,"Category",db.categories(user));
        EditText date=input(box,"Date",InputType.TYPE_CLASS_DATETIME|InputType.TYPE_DATETIME_VARIATION_DATE);
        date.setText(today()); date.setFocusable(false); date.setClickable(true);
        date.setOnClickListener(v->{LocalDate d=LocalDate.parse(value(date));
            DatePickerDialog dialog=new DatePickerDialog(this,(picker,y,m,day)->date.setText(LocalDate.of(y,m+1,day).toString()),d.getYear(),d.getMonthValue()-1,d.getDayOfMonth());
            dialog.getDatePicker().setMaxDate(System.currentTimeMillis()); dialog.show();});
        EditText note=input(box,"Details (optional)",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        button(box,"Save transaction",true,()->{
            long cents=amount(amt); if(cents<0)return;
            if(value(note).length()>250){note.setError("Maximum 250 characters");return;}
            String kind=type.getSelectedItem().toString(), selectedDate=value(date);
            String selectedCategory=category.getSelectedItem().toString(), details=value(note);
            cloud(()->db.addEntry(user,kind,cents,selectedCategory,selectedDate,details),()->{
                String entryMonth=selectedDate.substring(0,7); long limit=db.budget(user,entryMonth), spent=db.total(user,"Expense",entryMonth);
                dashboard(); msg("Transaction saved");
                if(kind.equals("Expense") && limit>0 && spent>=limit) budgetWarning(entryMonth,spent,limit);
            },this::loadDashboard);
        });
        button(content,"Back to dashboard",false,this::dashboard);
    }
    private void budgetWarning(String month,long spent,long limit) {
        new AlertDialog.Builder(this).setTitle(spent>limit?"Budget exceeded":"Budget reached")
                .setMessage(month+" spending: "+money(spent)+"\nBudget limit: "+money(limit)).setPositiveButton("OK",null).show();
    }
    private void budgetScreen() {
        reset("budget"); heading("Monthly budget","Set a spending limit for "+month());
        LinearLayout box=card(); EditText amt=input(box,"Budget amount (LKR)",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        long old=db.budget(user,month()); if(old>0) amt.setText(BigDecimal.valueOf(old,2).toPlainString());
        button(box,"Save budget",true,()->{long cents=amount(amt); if(cents<0)return;
            String m=month(); cloud(()->db.setBudget(user,m,cents),()->{long spent=db.total(user,"Expense",m);
                dashboard();msg("Budget saved"); if(spent>=cents)budgetWarning(m,spent,cents);},this::loadDashboard);});
        button(content,"Back to dashboard",false,this::dashboard);
    }
    private void spendingChart() {
        LinearLayout chart=card(); text(chart,"Spending by category",18,DARK,true);
        Map<String,Long> data=db.breakdown(user,month()); long total=db.total(user,"Expense",month());
        text(chart,"Total: "+money(total),16,DARK,true);
        if(data.isEmpty()) text(chart,"No expenses recorded this month",15,MUTED,false);
        for(Map.Entry<String,Long> row:data.entrySet()) {
            int percent=(int)Math.round(100.0*row.getValue()/total);
            text(chart,row.getKey()+"  •  "+money(row.getValue())+" ("+percent+"%)",14,DARK,false);
            // A horizontal bar chart: bar width is the fraction of total spending.
            LinearLayout track=new LinearLayout(this); track.setBackground(background(Color.rgb(226,237,234),6));
            track.setWeightSum(1f); View bar=new View(this);bar.setBackground(background(GREEN,6));
            track.addView(bar,new LinearLayout.LayoutParams(0,dp(14),(float)((double)row.getValue()/total)));
            chart.addView(track,new LinearLayout.LayoutParams(-1,dp(14)));
        }
    }
    private void reportScreen() {
        reset("reports"); heading("Categories & reports","Monthly expense breakdown · "+month());
        spendingChart();
        LinearLayout categories=card(); text(categories,"Manage categories",18,DARK,true);
        text(categories,android.text.TextUtils.join("  •  ",db.categories(user)),15,MUTED,false);
        EditText name=input(categories,"New category",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        button(categories,"Add category",true,()->{String n=value(name);
            if(n.isEmpty()||n.length()>40){name.setError("Enter 1–40 characters");return;}
            if(db.categories(user).stream().anyMatch(c->c.equalsIgnoreCase(n))){name.setError("Category already exists");return;}
            cloud(()->db.addCategory(user,n),()->{msg("Category added");reportScreen();},this::loadDashboard);});
        button(content,"Back to dashboard",false,this::dashboard);
    }
    private void history() {
        reset("history"); heading("Transaction history","All recorded income and expenses");
        button(content,"Back to dashboard",false,this::dashboard);
        List<CloudStore.Entry> list=db.entries(user);
        if(list.isEmpty())text(content,"No transactions yet",16,MUTED,false);
        for(CloudStore.Entry e:list){
            LinearLayout row=card(); text(row,e.type+" · "+e.category,17,DARK,true);
            text(row,(e.type.equals("Income")?"+ ":"− ")+money(e.cents),19,e.type.equals("Income")?GREEN:RED,true);
            text(row,e.day+(e.note.isEmpty()?"":" · "+e.note),14,MUTED,false);
            button(row,"Delete",false,()->new AlertDialog.Builder(this).setTitle("Delete transaction?")
                    .setMessage("This will update your balance and reports.").setNegativeButton("Cancel",null)
                    .setPositiveButton("Delete",(d,w)->cloud(()->db.deleteEntry(user,e.id),this::history,this::loadDashboard)).show());
        }
    }
}
