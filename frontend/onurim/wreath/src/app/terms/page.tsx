import type { Metadata } from 'next'
import Link from 'next/link'
import { Bullets, LegalDoc, type LegalSection } from '@/components/legal/LegalDoc'
import { BRAND_NAME } from '@/lib/brand'
import { pageMetadata } from '@/lib/site'
import { BUSINESS, TERMS_EFFECTIVE_DATE, TERMS_VERSION } from '@/lib/legal'

export const metadata: Metadata = pageMetadata('/terms', '이용약관', `${BRAND_NAME} 이용약관`)

const sections: LegalSection[] = [
  {
    id: 'purpose',
    title: '목적',
    body: (
      <p>
        이 약관은 {BUSINESS.companyName}(이하 &lsquo;회사&rsquo;)가 운영하는 {BRAND_NAME}(이하 &lsquo;서비스&rsquo;)를 이용할
        때 회사와 이용자의 권리·의무와 책임을 정합니다.
      </p>
    ),
  },
  {
    id: 'definitions',
    title: '정의',
    body: (
      <Bullets
        items={[
          '이용자: 이 약관에 따라 서비스를 이용하는 회원과 비회원',
          '회원: 카카오 로그인으로 가입한 이용자',
          '비회원: 가입하지 않고 주문하는 이용자',
          '꽃집: 회사와 제휴해 주문받은 화환을 제작·배송하는 업체',
        ]}
      />
    ),
  },
  {
    id: 'terms-change',
    title: '약관의 게시와 변경',
    body: (
      <>
        <p>회사는 이 약관을 서비스 화면에 게시합니다.</p>
        <p>
          회사는 관련 법령을 위반하지 않는 범위에서 약관을 바꿀 수 있고, 바꾸면 시행 7일 전부터(이용자에게 불리한 경우 30일
          전부터) 서비스 화면으로 알립니다.
        </p>
      </>
    ),
  },
  {
    id: 'service',
    title: '서비스의 내용',
    body: (
      <Bullets
        items={[
          '부고·청첩장 링크나 문구를 읽어 행사 장소·일시를 정리',
          '배송 지역의 꽃집과 상품 안내',
          '화환 주문 접수와 꽃집 전달',
          '주문 진행 상태와 배송 완료 사진 안내',
        ]}
      />
    ),
  },
  {
    id: 'member',
    title: '회원 가입과 탈퇴',
    body: (
      <>
        <p>회원 가입은 두 가지 방법으로 할 수 있습니다. 만 14세 미만은 가입할 수 없습니다.</p>
        <Bullets
          items={[
            '일반 회원가입: 회원가입 화면에서 아이디·비밀번호와 회원 정보를 입력하고 이 약관과 개인정보 수집·이용에 동의하면 가입됩니다.',
            '카카오 간편로그인: 카카오로 시작하기를 누르고 카카오 동의 화면에서 정보 제공에 동의하면 가입됩니다. 카카오로 시작하면 이 약관과 개인정보처리방침에 동의한 것으로 봅니다.',
          ]}
        />
        <p>
          가입할 때 이름과 휴대폰 번호는 필수로, 성별·연령대·생일·출생연도는 선택으로 받습니다. 선택 정보와 광고성 정보 수신에
          동의하지 않아도 가입과 주문에는 제한이 없습니다.
        </p>
        <p>회원은 언제든지 탈퇴할 수 있습니다. 탈퇴하면 회원 정보는 파기하되, 법령에 따라 보관해야 하는 주문 기록은 정해진 기간 동안 보관합니다.</p>
        <p>회원이 타인의 정보를 도용하거나 서비스 운영을 방해하면 회사는 이용을 제한할 수 있습니다.</p>
      </>
    ),
  },
  {
    id: 'order',
    title: '주문과 계약의 성립',
    body: (
      <>
        <p>이용자가 주문서를 작성하고 결제를 마치면 주문이 접수되고, 꽃집이 주문을 수락하면 계약이 성립합니다.</p>
        <p>
          꽃집이 주문을 받을 수 없는 경우(배송 불가 지역·일시, 재고 부족 등) 회사는 이용자에게 알리고 결제 금액 전액을
          환불합니다.
        </p>
        <p>
          부고·청첩 읽기 결과와 추천은 참고용입니다. 이용자는 주문 전에 장소, 일시, 받는 분, 리본 문구를 직접 확인해야
          하며, 잘못 입력된 정보로 생긴 문제는 회사가 책임지지 않습니다.
        </p>
      </>
    ),
  },
  {
    id: 'cancel',
    title: '주문 취소와 환불',
    body: (
      <>
        <p>화환은 주문에 맞춰 제작하는 상품이라 아래 기준으로 취소·환불합니다.</p>
        <Bullets
          items={[
            '꽃집이 주문을 수락하기 전에는 언제든지 취소할 수 있고, 결제 금액 전액을 환불합니다.',
            '꽃집이 수락한 뒤에도 배송 일자 전날 23시 59분(한국 시간)까지 취소하면 전액 환불합니다.',
            '배송 일자 당일에 꽃집이 이미 수락한 주문은 제작이 시작되어 이용자 사정으로 취소할 수 없습니다. 다만 회사 또는 꽃집의 잘못으로 배송되지 않은 경우에는 전액 환불합니다.',
            '환불은 결제한 수단으로 하며, 결제 수단에 따라 처리 기간이 다를 수 있습니다.',
          ]}
        />
      </>
    ),
  },
  {
    id: 'delivery',
    title: '배송',
    body: (
      <>
        <p>화환은 주문을 수락한 꽃집이 지정한 장소와 일시에 맞춰 배송합니다.</p>
        <p>배송을 마치면 꽃집이 촬영한 배송 완료 사진을 주문하신 분(번호가 있으면 받는 분에게도) 문자로 보내 드립니다.</p>
        <p>천재지변, 행사장 사정 등 회사와 꽃집이 통제할 수 없는 사유로 배송이 늦어지거나 어려우면 이용자에게 알리고 협의합니다.</p>
      </>
    ),
  },
  {
    id: 'liability',
    title: '책임의 제한',
    body: (
      <Bullets
        items={[
          '회사는 천재지변, 통신 장애 등 불가항력으로 서비스를 제공하지 못한 경우 책임을 지지 않습니다.',
          '회사는 이용자의 잘못으로 생긴 서비스 이용 장애에 책임을 지지 않습니다.',
          '생화의 특성상 꽃의 종류와 색상은 계절과 수급에 따라 사진과 다를 수 있으며, 꽃집은 같은 가격대의 비슷한 꽃으로 대체할 수 있습니다.',
        ]}
      />
    ),
  },
  {
    id: 'dispute',
    title: '분쟁 해결과 관할',
    body: (
      <>
        <p>
          서비스 이용에 관한 불만이나 분쟁은 {BUSINESS.contactEmail}로 문의해 주시면 성실히 처리합니다. 소비자는 한국소비자원
          등 분쟁조정기관에 조정을 신청할 수 있습니다.
        </p>
        <p>분쟁으로 소송이 제기되면 민사소송법에 따른 관할 법원으로 합니다.</p>
      </>
    ),
  },
  {
    id: 'addendum',
    title: '부칙',
    body: (
      <>
        <p>
          이 약관은 {TERMS_EFFECTIVE_DATE}부터 시행합니다. ({TERMS_VERSION})
        </p>
        <p>
          개인정보 처리에 관한 내용은{' '}
          <Link href="/privacy" className="font-semibold text-gray-900 underline">
            개인정보처리방침
          </Link>
          을 따릅니다.
        </p>
      </>
    ),
  },
]

export default function TermsPage() {
  return (
    <LegalDoc
      title="이용약관"
      effectiveDate={TERMS_EFFECTIVE_DATE}
      intro={<p>{BRAND_NAME} 서비스를 이용해 주셔서 감사합니다. 서비스를 이용하기 전에 아래 약관을 읽어 주세요.</p>}
      sections={sections}
    />
  )
}
