
package com.medicaloffice.app

import android.app.Activity
import android.os.Bundle
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Typeface
import android.text.InputType
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Store(ctx: Activity) : SQLiteOpenHelper(ctx, "medical_office.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE medicines(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT,company TEXT,batch TEXT,expiry TEXT,qty REAL,unit TEXT,cost REAL)")
        db.execSQL("CREATE TABLE distributions(id INTEGER PRIMARY KEY AUTOINCREMENT,medicine_id INTEGER,camp TEXT,qty REAL,date TEXT)")
        db.execSQL("CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,amount REAL,date TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun addMedicine(n:String,c:String,b:String,e:String,q:Double,u:String,cost:Double) {
        val v=ContentValues().apply {
            put("name",n); put("company",c); put("batch",b)
            put("expiry",e); put("qty",q); put("unit",u); put("cost",cost)
        }
        writableDatabase.insert("medicines",null,v)
    }

    fun medicines() = readableDatabase.rawQuery(
        "SELECT id,name,company,batch,expiry,qty,unit,cost FROM medicines ORDER BY name",null
    )

    fun distribute(id:Int,camp:String,q:Double,date:String):Boolean {
        val db=writableDatabase
        val c=db.rawQuery("SELECT qty FROM medicines WHERE id=?", arrayOf(id.toString()))
        if(!c.moveToFirst()){c.close();return false}
        val have=c.getDouble(0)
        c.close()
        if(camp.isBlank() || q<=0 || q>have)return false
        db.execSQL("UPDATE medicines SET qty=qty-? WHERE id=?", arrayOf(q,id))
        db.execSQL("INSERT INTO distributions(medicine_id,camp,qty,date) VALUES(?,?,?,?)",
            arrayOf(id,camp,q,date))
        return true
    }

    fun expense(t:String,a:Double,d:String) {
        val v=ContentValues().apply { put("title",t); put("amount",a); put("date",d) }
        writableDatabase.insert("expenses",null,v)
    }

    fun summary():String {
        val m=readableDatabase.rawQuery(
            "SELECT COUNT(*),COALESCE(SUM(qty*cost),0) FROM medicines",null)
        m.moveToFirst()
        val out="ওষুধের আইটেম: ${m.getInt(0)} | মজুদের মূল্য: ৳${m.getDouble(1)}"
        m.close()
        val d=readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(qty),0) FROM distributions",null)
        d.moveToFirst()
        val result=out+"\nমোট বিতরণ: ${d.getDouble(0)}"
        d.close()
        return result
    }
}

class MainActivity : Activity() {
    private lateinit var db: Store
    private lateinit var body: LinearLayout

    private fun field(hint:String,numeric:Boolean=false) = EditText(this).apply {
        this.hint=hint
        textSize=15f
        setSingleLine(true)
        if(numeric) inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        setPadding(18,8,18,8)
    }

    private fun button(label:String,action:()->Unit) =
        Button(this).apply { text=label; setOnClickListener { action() } }

    private fun heading(s:String) = TextView(this).apply {
        text=s
        textSize=20f
        typeface=Typeface.DEFAULT_BOLD
        setPadding(0,18,0,8)
    }

    private fun today() = SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())

    private fun toast(s:String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()

    private fun refresh() {
        body.removeAllViews()
        body.addView(heading("Medical Office"))
        body.addView(TextView(this).apply {
            text=db.summary()
            textSize=15f
            setPadding(12,12,12,12)
        })

        body.addView(heading("নতুন ওষুধ যোগ করুন"))
        val n=field("ওষুধের নাম")
        val co=field("কোম্পানি")
        val ba=field("ব্যাচ")
        val ex=field("মেয়াদ (YYYY-MM)")
        val q=field("পরিমাণ",true)
        val u=field("একক (পিস/পাতা/বোতল)")
        val cost=field("প্রতি এককের ক্রয়মূল্য",true)

        listOf(n,co,ba,ex,q,u,cost).forEach { body.addView(it) }

        body.addView(button("ওষুধ সংরক্ষণ") {
            val qty=q.text.toString().toDoubleOrNull() ?: 0.0
            val price=cost.text.toString().toDoubleOrNull() ?: 0.0
            if(n.text.isBlank() || qty<=0) {
                toast("ওষুধের নাম ও সঠিক পরিমাণ দিন")
            } else {
                db.addMedicine(n.text.toString(),co.text.toString(),
                    ba.text.toString(),ex.text.toString(),qty,
                    u.text.toString().ifBlank{"পিস"},price)
                toast("ওষুধ সংরক্ষণ হয়েছে")
                refresh()
            }
        })

        body.addView(heading("মেডিকেল ক্যাম্পে বিতরণ"))
        val camp=field("ক্যাম্পের নাম")
        val medId=field("ওষুধ ID",true)
        val amount=field("বিতরণের পরিমাণ",true)
        listOf(camp,medId,amount).forEach { body.addView(it) }

        body.addView(button("বিতরণ সংরক্ষণ") {
            val ok=db.distribute(
                medId.text.toString().toIntOrNull() ?: -1,
                camp.text.toString(),
                amount.text.toString().toDoubleOrNull() ?: 0.0,
                today()
            )
            toast(if(ok) "বিতরণ হয়েছে, মজুদ কমেছে"
                else "ID বা পরিমাণ যাচাই করুন")
            refresh()
        })

        body.addView(heading("দৈনিক খরচ"))
        val title=field("খরচের বিবরণ")
        val money=field("টাকার পরিমাণ",true)
        body.addView(title)
        body.addView(money)

        body.addView(button("খরচ সংরক্ষণ") {
            val a=money.text.toString().toDoubleOrNull() ?: 0.0
            if(title.text.isBlank() || a<=0) {
                toast("বিবরণ ও সঠিক টাকা দিন")
            } else {
                db.expense(title.text.toString(),a,today())
                toast("খরচ সংরক্ষণ হয়েছে")
                refresh()
            }
        })

        body.addView(heading("ওষুধের মজুদ তালিকা"))
        val c=db.medicines()
        while(c.moveToNext()) {
            val line="ID ${c.getInt(0)} • ${c.getString(1)}\n"+
                "কোম্পানি: ${c.getString(2)} | ব্যাচ: ${c.getString(3)}\n"+
                "মেয়াদ: ${c.getString(4)} | মজুদ: ${c.getDouble(5)} "+
                "${c.getString(6)} | ক্রয়মূল্য: ৳${c.getDouble(7)}"
            body.addView(TextView(this).apply {
                text=line
                textSize=14f
                setPadding(12,12,12,12)
            })
            body.addView(View(this).apply {
                setBackgroundColor(0xFFDDDDDD.toInt())
                layoutParams=LinearLayout.LayoutParams(-1,1)
            })
        }
        c.close()

        body.addView(TextView(this).apply {
            text="এই প্রাথমিক সংস্করণে তথ্য এই ফোনে অফলাইনে থাকে। অনলাইন সিঙ্ক, নিরাপদ লগইন ও একাধিক Admin এখনো যুক্ত হয়নি।"
            textSize=13f
            setPadding(8,24,8,24)
        })
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        db=Store(this)
        val scroll=ScrollView(this)
        body=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(18,12,18,24)
        }
        scroll.addView(body)
        setContentView(scroll)
        refresh()
    }
}
