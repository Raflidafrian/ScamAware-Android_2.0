package id.rafli.scamaware;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class EducationDetailActivity extends AppCompatActivity {

    private TextView txtDetailTitle;
    private TextView txtDetailDescription;
    private TextView txtDetailContent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_education_detail);

        txtDetailTitle = findViewById(R.id.txtDetailTitle);
        txtDetailDescription = findViewById(R.id.txtDetailDescription);
        txtDetailContent = findViewById(R.id.txtDetailContent);

        String title = getIntent().getStringExtra("title");
        String description = getIntent().getStringExtra("description");
        String content = getIntent().getStringExtra("content");

        txtDetailTitle.setText(title);
        txtDetailDescription.setText(description);
        txtDetailContent.setText(content);
    }
}