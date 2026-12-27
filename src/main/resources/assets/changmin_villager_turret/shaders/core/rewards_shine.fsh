#version 150

// _shine.png: 빨강 = 빛이 지나가는 때(0~1), 초록 = 세기. 3초마다 한 번 훑고 지나갑니다.
uniform sampler2D Sampler0;
uniform float GameTime;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 mask = texture(Sampler0, texCoord0);
    float sweep = (mod(GameTime * 1200.0, 3.0) - 0.3) / 1.3;
    float behind = sweep - mask.r;
    float band = behind > 0.0 && behind < 0.045 ? 0.6 : behind > 0.07 && behind < 0.085 ? 0.35 : 0.0;
    float alpha = band * mask.g * mask.a;
    if (alpha < 0.01) discard;
    fragColor = vec4(1.0, 0.985, 0.9, alpha);
}
