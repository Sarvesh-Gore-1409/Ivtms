import pandas as pd
import numpy as np
from sklearn.ensemble import RandomForestClassifier
from sklearn.tree import DecisionTreeClassifier
from sklearn.linear_model import LinearRegression
import joblib
import os

# Ensure we're in the right directory
os.chdir(os.path.dirname(os.path.abspath(__file__)))

print("Generating dummy data and training models...")

# ---------------------------------------------------
# MODULE 1: Insurance Fraud Detection
# ---------------------------------------------------
# Inputs: claim_amount, vehicle_age, number_of_claims, policy_duration
# Output: FRAUD, GENUINE
np.random.seed(42)
n_samples = 500

claim_amount = np.random.uniform(5000, 100000, n_samples)
vehicle_age = np.random.randint(1, 20, n_samples)
number_of_claims = np.random.randint(0, 5, n_samples)
policy_duration = np.random.randint(1, 10, n_samples)

# Simple logic for dummy data: high claims + old vehicle + many previous claims = more likely FRAUD
fraud_prob = (claim_amount / 100000) * 0.4 + (vehicle_age / 20) * 0.3 + (number_of_claims / 5) * 0.3
labels_fraud = np.where(fraud_prob > 0.5, 'FRAUD', 'GENUINE')

X_fraud = pd.DataFrame({
    'claim_amount': claim_amount,
    'vehicle_age': vehicle_age,
    'number_of_claims': number_of_claims,
    'policy_duration': policy_duration
})
y_fraud = labels_fraud

rf_model = RandomForestClassifier(n_estimators=50, random_state=42)
rf_model.fit(X_fraud, y_fraud)
joblib.dump(rf_model, 'fraud_model.pkl')
print("Saved fraud_model.pkl")

# ---------------------------------------------------
# MODULE 2: PUC Risk Prediction
# ---------------------------------------------------
# Inputs: vehicle_age, co_value, hc_value
# Output: PASS, FAIL, HIGH RISK
co_value = np.random.uniform(0.1, 5.0, n_samples)
hc_value = np.random.uniform(10, 1000, n_samples)

# Logic: high co and hc = FAIL, medium = HIGH RISK, low = PASS
puc_labels = []
for co, hc, age in zip(co_value, hc_value, vehicle_age):
    if co > 3.0 or hc > 700:
        puc_labels.append('FAIL')
    elif (co > 2.0 and hc > 400) or age > 15:
        puc_labels.append('HIGH RISK')
    else:
        puc_labels.append('PASS')

X_puc = pd.DataFrame({
    'vehicle_age': vehicle_age,
    'co_value': co_value,
    'hc_value': hc_value
})
y_puc = np.array(puc_labels)

dt_model = DecisionTreeClassifier(random_state=42, max_depth=5)
dt_model.fit(X_puc, y_puc)
joblib.dump(dt_model, 'puc_model.pkl')
print("Saved puc_model.pkl")

# ---------------------------------------------------
# MODULE 3: AQI Forecasting
# ---------------------------------------------------
# Inputs: pm25, pm10, temperature
# Output: predicted_aqi (numeric)
pm25 = np.random.uniform(10, 300, n_samples)
pm10 = np.random.uniform(20, 400, n_samples)
temperature = np.random.uniform(10, 45, n_samples)

# Simple relation for aqi
aqi = (pm25 * 0.8) + (pm10 * 0.5) + (temperature * 0.2) + np.random.normal(0, 10, n_samples)

X_aqi = pd.DataFrame({
    'pm25': pm25,
    'pm10': pm10,
    'temperature': temperature
})
y_aqi = aqi

lr_model = LinearRegression()
lr_model.fit(X_aqi, y_aqi)
joblib.dump(lr_model, 'aqi_model.pkl')
print("Saved aqi_model.pkl")

print("All models trained successfully!")
