import serial
import time
import sys

port = '/dev/ttyACM0'
baud = 115200

print(f"Opening {port} at {baud}...")
try:
    # Open without raising DTR/RTS automatically
    ser = serial.Serial(port, baud, timeout=1, dsrdtr=False, rtscts=False)
except Exception as e:
    print(f"Error opening port: {e}")
    sys.exit(1)

# Release both lines first
ser.setDTR(False)
ser.setRTS(False)
time.sleep(0.1)

# Espressif standard auto-reset sequence into NORMAL RUN MODE:
# EN (RTS) is driven LOW (which is RTS=True on CH340), then HIGH (RTS=False)
# GPIO0 (DTR) is kept HIGH (DTR=False) to boot into SPI Flash
print("Software triggering normal boot reset (DTR=False, RTS=True -> False)...")
ser.setRTS(True)
time.sleep(0.2)
ser.setRTS(False)
time.sleep(0.5)

start_time = time.time()
print("Reading serial data for 15 seconds...\n")

while time.time() - start_time < 15:
    if ser.in_waiting > 0:
        line = ser.readline()
        try:
            decoded = line.decode('utf-8', errors='replace').strip()
            if decoded:
                print(decoded)
        except Exception as e:
            print(f"Error decoding: {e}")
    else:
        time.sleep(0.01)

ser.close()
print("\nReading complete.")
