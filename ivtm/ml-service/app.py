from flask import Flask, request, jsonify
import joblib
import pandas as pd
import os

app = Flask(__name__)

# Load models
base_dir = os.path.dirname(os.path.abspath(__file__))
fraud_model = joblib.load(os.path.join(base_dir, 'fraud_model.pkl'))
puc_model = joblib.load(os.path.join(base_dir, 'puc_model.pkl'))
aqi_model = joblib.load(os.path.join(base_dir, 'aqi_model.pkl'))

@app.route('/predict/fraud', methods=['POST'])
def predict_fraud():
    data = request.get_json()
    try:
        # Create DataFrame for model input
        df = pd.DataFrame([{
            'claim_amount': data['claim_amount'],
            'vehicle_age': data['vehicle_age'],
            'number_of_claims': data['number_of_claims'],
            'policy_duration': data['policy_duration']
        }])
        
        prediction = fraud_model.predict(df)[0]
        # Example to get probability/score:
        score = max(fraud_model.predict_proba(df)[0]) * 100
        
        return jsonify({
            'prediction': prediction,
            'fraud_score': round(score, 2)
        })
    except Exception as e:
        return jsonify({'error': str(e)}), 400

@app.route('/predict/puc', methods=['POST'])
def predict_puc():
    data = request.get_json()
    try:
        df = pd.DataFrame([{
            'vehicle_age': data['vehicle_age'],
            'co_value': data['co_value'],
            'hc_value': data['hc_value']
        }])
        
        prediction = puc_model.predict(df)[0]
        
        return jsonify({
            'prediction': prediction
        })
    except Exception as e:
        return jsonify({'error': str(e)}), 400

@app.route('/predict/aqi', methods=['POST'])
def predict_aqi():
    data = request.get_json()
    try:
        df = pd.DataFrame([{
            'pm25': data['pm25'],
            'pm10': data['pm10'],
            'temperature': data['temperature']
        }])
        
        prediction = aqi_model.predict(df)[0]
        
        return jsonify({
            'prediction': round(prediction, 2)
        })
    except Exception as e:
        return jsonify({'error': str(e)}), 400

if __name__ == '__main__':
    app.run(host='0.0.0.0', port=5000, debug=True)
